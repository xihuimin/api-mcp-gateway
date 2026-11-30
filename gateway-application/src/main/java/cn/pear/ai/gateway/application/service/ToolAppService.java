package cn.pear.ai.gateway.application.service;

import static cn.pear.ai.gateway.application.constant.TraceConstants.TRACE_ID_MDC_KEY;
import static cn.pear.ai.gateway.domain.constant.BizErrorCodeEnum.FORBIDDEN;
import static cn.pear.ai.gateway.domain.constant.BizErrorCodeEnum.NOT_FOUND;
import static cn.pear.ai.gateway.domain.constant.BizErrorCodeEnum.TOOL_QUOTA_UNAVAILABLE;

import cn.pear.ai.gateway.application.command.CallToolCommand;
import cn.pear.ai.gateway.application.command.ImportOpenApiCommand;
import cn.pear.ai.gateway.application.command.ImportOpenApiUrlCommand;
import cn.pear.ai.gateway.application.constant.ToolCallErrorCodeEnum;
import cn.pear.ai.gateway.application.converter.SourceSummaryConverter;
import cn.pear.ai.gateway.application.dto.CallToolFailureDetailDTO;
import cn.pear.ai.gateway.application.dto.CallToolResultDTO;
import cn.pear.ai.gateway.application.constant.CallToolStatusEnum;
import cn.pear.ai.gateway.application.dto.McpClientIdentityDTO;
import cn.pear.ai.gateway.application.dto.SourceSummaryDTO;
import cn.pear.ai.gateway.application.dto.ToolDTO;
import cn.pear.ai.gateway.application.dto.ToolDetailDTO;
import cn.pear.ai.gateway.application.dto.ToolSummaryDTO;
import cn.pear.ai.gateway.domain.exception.BizException;
import cn.pear.ai.gateway.domain.gateway.DownstreamGateway;
import cn.pear.ai.gateway.domain.gateway.OpenApiGateway;
import cn.pear.ai.gateway.domain.gateway.OpenApiSourceGateway;
import cn.pear.ai.gateway.domain.gateway.ToolCallQuotaGateway;
import cn.pear.ai.gateway.domain.model.access.ApiKeyFormat;
import cn.pear.ai.gateway.domain.model.gateway.EnableStatusEnum;
import cn.pear.ai.gateway.domain.model.source.OpenApiOriginalOperation;
import cn.pear.ai.gateway.domain.model.tool.DownstreamFailureCodeEnum;
import cn.pear.ai.gateway.domain.model.tool.ToolCallAudit;
import cn.pear.ai.gateway.domain.model.tool.ToolCallAuditPolicy;
import cn.pear.ai.gateway.domain.model.tool.ToolCallAuditStatusEnum;
import cn.pear.ai.gateway.domain.model.tool.ToolExecution;
import cn.pear.ai.gateway.domain.repository.ApiSourceRepository;
import cn.pear.ai.gateway.domain.repository.ToolCallLogRepository;
import cn.pear.ai.gateway.domain.repository.ToolRepository;

import lombok.extern.slf4j.Slf4j;

import org.slf4j.MDC;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

/**
 * 编排 OpenAPI 导入、来源与工具管理、MCP 工具执行及审计。
 *
 * @author LTWind
 * @date 2026/11/20
 */
@Service
@Slf4j
public class ToolAppService {
    private static final Pattern LOGGABLE_IDENTIFIER = Pattern.compile("[A-Za-z0-9_-]{1,64}");

    private final AccessAppService accessAppService;
    private final OpenApiGateway openApiGateway;
    private final ToolRegistrationAppService toolRegistrationAppService;
    private final ToolRepository toolRepository;
    private final ToolCallLogRepository toolCallLogRepository;
    private final DownstreamGateway downstreamGateway;
    private final OpenApiSourceGateway openApiSourceGateway;
    private final ApiSourceRepository apiSourceRepository;
    private final ToolCallQuotaGateway toolCallQuotaGateway;
    private final ToolCallAuditPolicy auditPolicy;

    public ToolAppService(
            AccessAppService accessAppService,
            OpenApiGateway openApiGateway,
            ToolRegistrationAppService toolRegistrationAppService,
            ToolRepository toolRepository,
            ToolCallLogRepository toolCallLogRepository,
            DownstreamGateway downstreamGateway,
            OpenApiSourceGateway openApiSourceGateway,
            ApiSourceRepository apiSourceRepository,
            ToolCallQuotaGateway toolCallQuotaGateway,
            ToolCallAuditPolicy auditPolicy) {
        this.accessAppService = accessAppService;
        this.openApiGateway = openApiGateway;
        this.toolRegistrationAppService = toolRegistrationAppService;
        this.toolRepository = toolRepository;
        this.toolCallLogRepository = toolCallLogRepository;
        this.downstreamGateway = downstreamGateway;
        this.openApiSourceGateway = openApiSourceGateway;
        this.apiSourceRepository = apiSourceRepository;
        this.toolCallQuotaGateway = toolCallQuotaGateway;
        this.auditPolicy = auditPolicy;
    }

    /**
     * 解析规范并将其原子发布到当前用户的目标网关。
     *
     * @param command 当前用例的输入命令
     * @return 本次发布的操作数
     */
    public int importOpenApi(ImportOpenApiCommand command) {
        accessAppService.requireOwner(command.userId(), command.gateway());
        return publishOpenApi(command);
    }

    /** 获取远程规范后使用同一发布流程。 */
    public int importOpenApiFromUrl(ImportOpenApiUrlCommand command) {
        accessAppService.requireOwner(command.userId(), command.gateway());
        byte[] specification = openApiSourceGateway.fetch(command.url());
        return publishOpenApi(
                new ImportOpenApiCommand(
                        command.userId(), command.gateway(), command.code(), command.name(),
                        specification, command.baseUrl()));
    }

    private int publishOpenApi(ImportOpenApiCommand command) {
        long started = System.nanoTime();
        String gateway = loggableIdentifier(command.gateway());
        String sourceCode = loggableIdentifier(command.code());
        log.info(
                "OpenAPI import started: gateway={}, sourceCode={}, userId={}",
                gateway, sourceCode, command.userId());
        var publication = openApiGateway.parse(command.specification(), command.baseUrl());
        long parsed = System.nanoTime();
        toolRegistrationAppService.publish(command, publication);
        int toolCount = publication.tools().size();
        log.info(
                "OpenAPI import published: gateway={}, sourceCode={}, toolCount={}, parseMs={}, publishMs={}",
                gateway,
                sourceCode,
                toolCount,
                TimeUnit.NANOSECONDS.toMillis(parsed - started),
                TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - parsed));
        return toolCount;
    }

    /** 列出目标网关的来源及各来源的工具数。 */
    @Transactional(readOnly = true)
    public List<SourceSummaryDTO> sources(long userId, String gateway) {
        accessAppService.requireOwner(userId, gateway);
        return apiSourceRepository.sources(gateway).stream()
                .map(SourceSummaryConverter::toDTO)
                .toList();
    }

    /**
     * 列出指定网关的工具与发布状态。
     *
     * @param userId 当前用户的记录主键
     * @param gateway 目标网关标识
     * @return 工具管理清单
     */
    @Transactional(readOnly = true)
    public List<ToolSummaryDTO> tools(long userId, String gateway) {
        accessAppService.requireOwner(userId, gateway);
        return toolRepository.tools(gateway).stream()
                .map(
                        tool ->
                                new ToolSummaryDTO(
                                        tool.toolId(),
                                        tool.toolName(),
                                        tool.description(),
                                        tool.sourceCode(),
                                        tool.status(),
                                        tool.presentInSource()))
                .toList();
    }

    /** 在管理网关中读取工具详情，不受发布状态限制。 */
    @Transactional(readOnly = true)
    public ToolDetailDTO toolDetail(long userId, String gateway, long toolId) {
        accessAppService.requireOwner(userId, gateway);
        var detail =
                toolRepository.detail(gateway, toolId).orElseThrow(() -> new BizException(NOT_FOUND));
        var original =
                openApiGateway.originalOperation(detail.sourceContent(), detail.method(), detail.path());
        return new ToolDetailDTO(
                Long.toString(detail.toolId()),
                detail.tool().name(),
                detail.tool().description(),
                detail.sourceCode(),
                detail.sourceName(),
                detail.status(),
                detail.presentInSource(),
                detail.method(),
                detail.path(),
                detail.tool().inputSchema(),
                original.map(OpenApiOriginalOperation::operation).orElse(null),
                original.map(OpenApiOriginalOperation::pathParameters).orElseGet(List::of));
    }

    /** 删除指定工具的发布记录，与同一网关的导入串行执行。 */
    @Transactional
    public void deleteTool(long userId, String gateway, long toolId) {
        accessAppService.requireOwnerForUpdate(userId, gateway);
        if (!toolRepository.deleteTool(gateway, toolId)) {
            throw new BizException(NOT_FOUND);
        }
    }

    /** 设置工具的启用状态。 */
    @Transactional
    public void setToolStatus(long userId, String gateway, long toolId, EnableStatusEnum status) {
        accessAppService.requireOwner(userId, gateway);
        if (!toolRepository.setToolStatus(gateway, toolId, status.code())) {
            throw new BizException(FORBIDDEN);
        }
    }

    /** 设置来源的启用状态。 */
    @Transactional
    public void setSourceStatus(long userId, String gateway, String sourceCode, EnableStatusEnum status) {
        accessAppService.requireOwner(userId, gateway);
        if (!apiSourceRepository.setSourceStatus(gateway, sourceCode, status.code())) {
            throw new BizException(FORBIDDEN);
        }
    }

    /**
     * 读取目标网关中当前可发现的工具描述。
     *
     * @param client 已通过逐请求校验的客户端身份
     * @return 可发现的工具列表
     */
    public List<ToolDTO> listTools(McpClientIdentityDTO client) {
        return toolRepository.list(client.gateway()).stream()
                .map(tool -> new ToolDTO(tool.name(), tool.description(), tool.inputSchema()))
                .toList();
    }

    /**
     * 按授权网关加载工具，校验参数并记录下游调用结果。
     *
     * @param client 已通过逐请求校验的客户端身份
     * @param command 当前用例的输入命令
     * @param startedAtNanos HTTP 请求进入 MCP 控制器时的单调时钟值
     * @return 工具执行或参数校验结果
     */
    public CallToolResultDTO callTool(McpClientIdentityDTO client, CallToolCommand command, long startedAtNanos) {
        // 按已鉴权的网关读取工具执行快照，snapshot 返回时已结束读事务。
        var snapshot = toolRegistrationAppService.snapshot(client.gateway(), command.name());
        Long toolId = null;
        CallToolResultDTO outcome = null;
        if (snapshot.isEmpty()) {
            outcome = new CallToolResultDTO(CallToolStatusEnum.UNKNOWN_TOOL, "Unknown tool");
        } else {
            ToolExecution execution = snapshot.orElseThrow();
            toolId = execution.toolId();
            try {
                var retryAfter = toolCallQuotaGateway.tryAcquire(client.keyId(), client.rateLimitPerHour());
                if (retryAfter.isPresent()) {
                    var code = ToolCallErrorCodeEnum.GATEWAY_RATE_LIMITED;
                    var failure = new CallToolFailureDetailDTO(
                            code.name(), code.message(), true, null, retryAfter.getAsLong(), List.of());
                    outcome = new CallToolResultDTO(CallToolStatusEnum.RATE_LIMITED, null, failure, null);
                }
            } catch (BizException unavailable) {
                if (unavailable.errorCode() != TOOL_QUOTA_UNAVAILABLE) {
                    throw unavailable;
                }
                var code = ToolCallErrorCodeEnum.GATEWAY_RATE_LIMIT_UNAVAILABLE;
                var failure = new CallToolFailureDetailDTO(
                        code.name(), code.message(), true, null, null, List.of());
                outcome = new CallToolResultDTO(CallToolStatusEnum.CALL_BLOCKED, null, failure, null);
            }

            if (outcome == null) {
                try {
                    var response = downstreamGateway.invoke(execution.sourceId(), execution.tool(), command.arguments());
                    if (!response.error()) {
                        outcome = new CallToolResultDTO(
                                CallToolStatusEnum.SUCCESS, response.text(), null, response.httpStatus());
                    } else {
                        var failure = response.failure();
                        var detail = new CallToolFailureDetailDTO(
                                failure.code().name(), failure.code().message(), failure.retryable(),
                                failure.timeoutMs(), failure.retryAfterSeconds(), failure.invalidFields());
                        CallToolStatusEnum callStatus =
                                failure.code() == DownstreamFailureCodeEnum.DOWNSTREAM_CIRCUIT_OPEN
                                        ? CallToolStatusEnum.CALL_BLOCKED : CallToolStatusEnum.DOWNSTREAM_ERROR;
                        outcome = new CallToolResultDTO(callStatus, null, detail, response.httpStatus());
                    }
                } catch (IllegalArgumentException invalid) {
                    outcome = new CallToolResultDTO(CallToolStatusEnum.INVALID_ARGUMENTS, "Invalid tool arguments");
                }
            }
        }

        ToolCallAuditStatusEnum status = switch (outcome.status()) {
            case SUCCESS -> ToolCallAuditStatusEnum.SUCCESS;
            case DOWNSTREAM_ERROR -> ToolCallAuditStatusEnum.FAILED;
            case RATE_LIMITED -> ToolCallAuditStatusEnum.RATE_LIMITED;
            default -> ToolCallAuditStatusEnum.BLOCKED;
        };
        String errorCode = switch (outcome.status()) {
            case SUCCESS -> null;
            case RATE_LIMITED, CALL_BLOCKED, DOWNSTREAM_ERROR -> outcome.failure().code();
            default -> outcome.status().name();
        };
        var requestArguments = status == ToolCallAuditStatusEnum.SUCCESS || status == ToolCallAuditStatusEnum.FAILED
                ? auditPolicy.requestArguments(command.arguments(), snapshot.orElseThrow().tool().bindings())
                : null;
        audit(new ToolCallAudit(
                MDC.get(TRACE_ID_MDC_KEY),
                auditGateway(client.gateway()),
                client.userId(),
                client.keyId(),
                toolId,
                loggableIdentifier(command.name()),
                status,
                errorCode,
                outcome.downstreamStatus(),
                elapsedMillis(startedAtNanos),
                requestArguments,
                status == ToolCallAuditStatusEnum.SUCCESS ? auditPolicy.responseLength(outcome.text()) : null));
        return outcome;
    }

    /**
     * 记录在鉴权阶段被拦截的工具调用。
     *
     * @param gateway 客户端请求的网关标识
     * @param failure 鉴权失败原因及已识别的身份信息
     * @param startedAtNanos HTTP 请求进入控制器时的单调时钟值
     */
    public void auditRejectedCall(String gateway, BizException failure, long startedAtNanos) {
        audit(ToolCallAudit.blocked(
                MDC.get(TRACE_ID_MDC_KEY), auditGateway(gateway), failure.userId(), failure.keyId(),
                failure.errorCode().name(), elapsedMillis(startedAtNanos)));
    }

    /**
     * 记录工具名或参数对象未通过入口校验的调用。
     *
     * @param client 已通过鉴权的客户端
     * @param startedAtNanos HTTP 请求进入控制器时的单调时钟值
     */
    public void auditInvalidArguments(McpClientIdentityDTO client, long startedAtNanos) {
        auditBlockedCall(client, CallToolStatusEnum.INVALID_ARGUMENTS.name(), startedAtNanos);
    }

    /**
     * 记录已鉴权但被会话或参数校验拦截的工具调用。
     *
     * @param client 已通过本次请求鉴权的客户端
     * @param reason 供审计查询使用的稳定原因码
     * @param startedAtNanos HTTP 请求进入控制器时的单调时钟值
     */
    public void auditBlockedCall(McpClientIdentityDTO client, String reason, long startedAtNanos) {
        audit(ToolCallAudit.blocked(
                MDC.get(TRACE_ID_MDC_KEY), auditGateway(client.gateway()), client.userId(), client.keyId(),
                reason, elapsedMillis(startedAtNanos)));
    }

    private void audit(ToolCallAudit entry) {
        // 用同一个 trace ID 关联应用日志与数据库审计，应用日志仅输出调用元数据。
        log.info(
                "Tool call completed: gateway={}, userId={}, keyId={}, toolId={}, toolName={}, "
                        + "status={}, errorCode={}, downstreamStatus={}, elapsedMs={}",
                loggableIdentifier(entry.gatewayId()),
                entry.userId(),
                entry.keyId(),
                entry.toolId(),
                entry.toolId() == null ? null : entry.toolName(),
                entry.status().name(),
                entry.errorCode(),
                entry.httpStatus(),
                entry.elapsedMs());
        toolCallLogRepository.audit(entry);
    }

    private static long elapsedMillis(long startedAtNanos) {
        return TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startedAtNanos);
    }

    private static String auditGateway(String gateway) {
        String safeGateway = loggableIdentifier(gateway);
        return safeGateway == null ? "[REDACTED]" : safeGateway;
    }

    private static String loggableIdentifier(String value) {
        return value != null
                        && LOGGABLE_IDENTIFIER.matcher(value).matches()
                        && !ApiKeyFormat.appearsIn(value)
                ? value
                : null;
    }
}
