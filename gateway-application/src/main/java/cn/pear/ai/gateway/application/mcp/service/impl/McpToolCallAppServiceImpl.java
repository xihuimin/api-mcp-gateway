package cn.pear.ai.gateway.application.mcp.service.impl;

import static cn.pear.ai.gateway.application.support.logging.TraceConstants.TRACE_ID_MDC_KEY;
import static cn.pear.ai.gateway.domain.support.constant.BizErrorCodeEnum.TOOL_QUOTA_UNAVAILABLE;

import cn.pear.ai.gateway.application.mcp.constant.ToolCallErrorCodeEnum;
import cn.pear.ai.gateway.application.mcp.service.McpToolCallAppService;
import cn.pear.ai.gateway.application.mcp.service.McpToolCatalogAppService;
import cn.pear.ai.gateway.application.support.logging.LogIdentifiers;
import cn.pear.ai.gateway.domain.mcp.adapter.port.ToolInvocationPort;
import cn.pear.ai.gateway.domain.mcp.model.valobj.CallToolStatusEnum;
import cn.pear.ai.gateway.domain.mcp.model.valobj.McpCallFailure;
import cn.pear.ai.gateway.domain.mcp.model.valobj.McpCallOutcome;
import cn.pear.ai.gateway.domain.mcp.model.valobj.McpClientIdentity;
import cn.pear.ai.gateway.domain.mcp.model.valobj.McpToolCall;
import cn.pear.ai.gateway.domain.mcp.model.valobj.ToolExecution;
import cn.pear.ai.gateway.domain.support.adapter.port.ToolCallQuotaGateway;
import cn.pear.ai.gateway.domain.support.adapter.repository.ToolCallLogRepository;
import cn.pear.ai.gateway.domain.support.exception.BizException;
import cn.pear.ai.gateway.domain.support.model.valobj.ToolCallAudit;
import cn.pear.ai.gateway.domain.support.model.valobj.ToolCallAuditStatusEnum;
import cn.pear.ai.gateway.domain.support.policy.ToolCallAuditPolicy;

import lombok.extern.slf4j.Slf4j;

import org.slf4j.MDC;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import cn.pear.ai.gateway.domain.support.model.valobj.DownstreamFailureCodeEnum;

import java.util.List;
import java.util.concurrent.TimeUnit;

@Service
@Slf4j
public class McpToolCallAppServiceImpl implements McpToolCallAppService {
    private final McpToolCatalogAppService mcpToolCatalogAppService;
    private final ToolCallLogRepository toolCallLogRepository;
    private final ToolInvocationPort toolInvocationPort;
    private final ToolCallQuotaGateway toolCallQuotaGateway;
    private final ToolCallAuditPolicy auditPolicy;

    public McpToolCallAppServiceImpl(
            McpToolCatalogAppService mcpToolCatalogAppService,
            ToolCallLogRepository toolCallLogRepository,
            ToolInvocationPort toolInvocationPort,
            ToolCallQuotaGateway toolCallQuotaGateway,
            ToolCallAuditPolicy auditPolicy) {
        this.mcpToolCatalogAppService = mcpToolCatalogAppService;
        this.toolCallLogRepository = toolCallLogRepository;
        this.toolInvocationPort = toolInvocationPort;
        this.toolCallQuotaGateway = toolCallQuotaGateway;
        this.auditPolicy = auditPolicy;
    }

    /**
     * 按授权网关加载工具，校验参数并记录下游调用结果。
     *
     * @param client 已通过逐请求校验的客户端身份
     * @param command 当前用例的输入命令
     * @param startedAtNanos HTTP 请求进入 MCP 控制器时的单调时钟值
     * @return 工具执行或参数校验结果
     */
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public McpCallOutcome callTool(
            McpClientIdentity client, McpToolCall command, long startedAtNanos) {
        // 按已鉴权的网关读取工具执行快照，目录查询返回时已结束读事务。
        var snapshot = mcpToolCatalogAppService.findExecution(client.gateway(), command.name());
        Long toolId = null;
        McpCallOutcome outcome = null;
        if (snapshot.isEmpty()) {
            outcome = new McpCallOutcome(CallToolStatusEnum.UNKNOWN_TOOL, "Unknown tool");
        } else {
            ToolExecution execution = snapshot.orElseThrow();
            toolId = execution.toolId();
            try {
                var retryAfter =
                        toolCallQuotaGateway.tryAcquire(client.keyId(), client.rateLimitPerHour());
                if (retryAfter.isPresent()) {
                    var code = ToolCallErrorCodeEnum.GATEWAY_RATE_LIMITED;
                    var failure =
                            new McpCallFailure(
                                    code.name(),
                                    code.message(),
                                    true,
                                    null,
                                    retryAfter.getAsLong(),
                                    List.of());
                    outcome =
                            new McpCallOutcome(
                                    CallToolStatusEnum.RATE_LIMITED, null, failure, null);
                }
            } catch (BizException unavailable) {
                if (unavailable.errorCode() != TOOL_QUOTA_UNAVAILABLE) {
                    throw unavailable;
                }
                var code = ToolCallErrorCodeEnum.GATEWAY_RATE_LIMIT_UNAVAILABLE;
                var failure =
                        new McpCallFailure(
                                code.name(), code.message(), true, null, null, List.of());
                outcome = new McpCallOutcome(CallToolStatusEnum.CALL_BLOCKED, null, failure, null);
            }

            if (outcome == null) {
                try {
                    var response =
                            toolInvocationPort.invoke(
                                    execution, command.arguments());
                    if (!response.error()) {
                        outcome =
                                new McpCallOutcome(
                                        CallToolStatusEnum.SUCCESS,
                                        response.text(),
                                        null,
                                        response.httpStatus());
                    } else {
                        var failure = response.failure();
                        var detail =
                                new McpCallFailure(
                                        failure.code().name(),
                                        failure.code().message(),
                                        failure.retryable(),
                                        failure.timeoutMs(),
                                        failure.retryAfterSeconds(),
                                        failure.invalidFields());
                        CallToolStatusEnum callStatus =
                                failure.code() == DownstreamFailureCodeEnum.DOWNSTREAM_CIRCUIT_OPEN
                                        ? CallToolStatusEnum.CALL_BLOCKED
                                        : CallToolStatusEnum.DOWNSTREAM_ERROR;
                        outcome =
                                new McpCallOutcome(callStatus, null, detail, response.httpStatus());
                    }
                } catch (IllegalArgumentException invalid) {
                    outcome =
                            new McpCallOutcome(
                                    CallToolStatusEnum.INVALID_ARGUMENTS, "Invalid tool arguments");
                }
            }
        }

        ToolCallAuditStatusEnum status =
                switch (outcome.status()) {
                    case SUCCESS -> ToolCallAuditStatusEnum.SUCCESS;
                    case DOWNSTREAM_ERROR -> ToolCallAuditStatusEnum.FAILED;
                    case RATE_LIMITED -> ToolCallAuditStatusEnum.RATE_LIMITED;
                    default -> ToolCallAuditStatusEnum.BLOCKED;
                };
        String errorCode =
                switch (outcome.status()) {
                    case SUCCESS -> null;
                    case RATE_LIMITED, CALL_BLOCKED, DOWNSTREAM_ERROR -> outcome.failure().code();
                    default -> outcome.status().name();
                };
        var requestArguments =
                status == ToolCallAuditStatusEnum.SUCCESS
                                || status == ToolCallAuditStatusEnum.FAILED
                        ? auditPolicy.requestArguments(
                                command.arguments(),
                                snapshot.orElseThrow().request().sensitiveArguments())
                        : null;
        audit(
                new ToolCallAudit(
                        MDC.get(TRACE_ID_MDC_KEY),
                        auditGateway(client.gateway()),
                        client.userId(),
                        client.keyId(),
                        toolId,
                        LogIdentifiers.safe(command.name()),
                        status,
                        errorCode,
                        outcome.downstreamStatus(),
                        elapsedMillis(startedAtNanos),
                        requestArguments,
                        status == ToolCallAuditStatusEnum.SUCCESS
                                ? auditPolicy.responseLength(outcome.text())
                                : null));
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
        audit(
                ToolCallAudit.blocked(
                        MDC.get(TRACE_ID_MDC_KEY),
                        auditGateway(gateway),
                        failure.userId(),
                        failure.keyId(),
                        failure.errorCode().name(),
                        elapsedMillis(startedAtNanos)));
    }

    /**
     * 记录工具名或参数对象未通过入口校验的调用。
     *
     * @param client 已通过鉴权的客户端
     * @param startedAtNanos HTTP 请求进入控制器时的单调时钟值
     */
    public void auditInvalidArguments(McpClientIdentity client, long startedAtNanos) {
        auditBlockedCall(client, CallToolStatusEnum.INVALID_ARGUMENTS.name(), startedAtNanos);
    }

    /**
     * 记录已鉴权但被会话或参数校验拦截的工具调用。
     *
     * @param client 已通过本次请求鉴权的客户端
     * @param reason 供审计查询使用的稳定原因码
     * @param startedAtNanos HTTP 请求进入控制器时的单调时钟值
     */
    public void auditBlockedCall(McpClientIdentity client, String reason, long startedAtNanos) {
        audit(
                ToolCallAudit.blocked(
                        MDC.get(TRACE_ID_MDC_KEY),
                        auditGateway(client.gateway()),
                        client.userId(),
                        client.keyId(),
                        reason,
                        elapsedMillis(startedAtNanos)));
    }

    private void audit(ToolCallAudit entry) {
        // 用同一个 trace ID 关联应用日志与数据库审计，应用日志仅输出调用元数据。
        log.info(
                "Tool call completed: gateway={}, userId={}, keyId={}, toolId={}, toolName={}, "
                        + "status={}, errorCode={}, downstreamStatus={}, elapsedMs={}",
                LogIdentifiers.safe(entry.gatewayId()),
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
        String safeGateway = LogIdentifiers.safe(gateway);
        return safeGateway == null ? "[REDACTED]" : safeGateway;
    }
}
