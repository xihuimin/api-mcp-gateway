package cn.pear.ai.gateway.application.mcp.service.message.impl;

import cn.pear.ai.gateway.application.mcp.command.McpMessageCommand;
import cn.pear.ai.gateway.application.mcp.constant.McpMethodEnum;
import cn.pear.ai.gateway.application.mcp.service.McpEndpointReadAppService;
import cn.pear.ai.gateway.application.mcp.service.message.ApiCatalogLookup;
import cn.pear.ai.gateway.application.mcp.service.message.McpMessageHandler;
import cn.pear.ai.gateway.application.support.logging.TraceConstants;
import cn.pear.ai.gateway.domain.mcp.adapter.port.McpToolContentCodec;
import cn.pear.ai.gateway.domain.mcp.model.valobj.GenericMcpTools;
import cn.pear.ai.gateway.domain.mcp.model.valobj.McpEndpointCall;
import cn.pear.ai.gateway.domain.mcp.model.valobj.McpClientIdentity;
import cn.pear.ai.gateway.domain.mcp.model.valobj.McpMessageResponse;
import cn.pear.ai.gateway.domain.mcp.model.valobj.McpRequestPayload;
import cn.pear.ai.gateway.domain.mcp.model.valobj.McpToolCall;
import cn.pear.ai.gateway.domain.protocol.exception.InvalidToolArgumentsException;
import cn.pear.ai.gateway.domain.protocol.model.valobj.ToolExecution;
import cn.pear.ai.gateway.domain.protocol.model.valobj.ToolRequestDefinition;
import cn.pear.ai.gateway.domain.protocol.service.ToolBindingService;
import cn.pear.ai.gateway.domain.support.model.valobj.BoundHttpRequest;
import cn.pear.ai.gateway.domain.support.model.valobj.CallToolStatusEnum;
import cn.pear.ai.gateway.domain.support.service.DownstreamCallService;
import cn.pear.ai.gateway.domain.support.model.valobj.ToolCallFailure;
import cn.pear.ai.gateway.domain.support.model.valobj.ToolCallOutcome;
import cn.pear.ai.gateway.domain.support.policy.LogIdentifier;
import cn.pear.ai.gateway.domain.support.service.ToolCallAuditService;
import cn.pear.ai.gateway.domain.support.service.ToolCallQuotaService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * 编排 tools/call 的额度检查、请求绑定、下游调用和审计。
 *
 * @author LTWind
 * @date 2026/12/2
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(propagation = Propagation.NOT_SUPPORTED)
public class ToolsCallMessageHandler implements McpMessageHandler {
    private static final int INVALID_PARAMS = -32602;

    private final McpToolContentCodec mcpToolContentCodec;
    private final ApiCatalogLookup apiCatalogLookup;
    private final McpEndpointReadAppService mcpEndpointReadAppService;
    private final ToolCallQuotaService toolCallQuotaService;
    private final ToolBindingService toolBindingService;
    private final DownstreamCallService downstreamCallService;
    private final ToolCallAuditService toolCallAuditService;

    @Override
    public McpMethodEnum method() {
        return McpMethodEnum.CALL_TOOL;
    }

    @Override
    public McpMessageResponse handle(McpMessageCommand command) {
        McpRequestPayload.Message message = command.message();
        if (message.toolCall() == null) {
            McpClientIdentity client = command.client();
            log.info("MCP tool call rejected: reason={}", CallToolStatusEnum.INVALID_ARGUMENTS);
            toolCallAuditService.recordBlocked(MDC.get(TraceConstants.TRACE_ID_MDC_KEY), client.gateway(),
                    client.userId(), client.keyId(), CallToolStatusEnum.INVALID_ARGUMENTS.name());
            return McpMessageResponse.reply(McpMessageResponse.errorReply(message.id(), INVALID_PARAMS,
                    "Expected a tool name and an arguments object"));
        }
        ToolCallOutcome outcome = callTool(command.client(), message.toolCall());
        // 用原请求 ID 回复。工具名或参数无效时返回协议错误，执行失败时在工具结果中标记 isError。
        Object id = message.id();
        Map<String, Object> reply = switch (outcome.status()) {
            case UNKNOWN_TOOL, INVALID_ARGUMENTS -> McpMessageResponse.errorReply(id, INVALID_PARAMS, outcome.text());
            case SUCCESS -> toolResult(id, outcome.text(), false);
            case RATE_LIMITED, CALL_BLOCKED, DOWNSTREAM_ERROR -> toolResult(id, toolErrorText(outcome), true);
        };
        return McpMessageResponse.reply(reply);
    }

    /**
     * 目录查询和端点执行共用调用额度。执行端点时完成参数绑定、下游调用和审计。
     *
     * @param client 已通过逐请求校验的客户端身份
     * @param command MCP 工具名称及外层参数
     * @return 目录或执行结果
     */
    public ToolCallOutcome callTool(McpClientIdentity client, McpToolCall command) {
        String traceId = MDC.get(TraceConstants.TRACE_ID_MDC_KEY);
        try {
            // 按 Key 统一扣额，超限时在读取目录或端点之前返回。
            Optional<ToolCallOutcome> rejection = toolCallQuotaService.acquire(client.keyId(), client.rateLimitPerHour());
            if (rejection.isPresent()) {
                return finish(client, command.name(), Map.of(), traceId, null, rejection.orElseThrow());
            }
            if (GenericMcpTools.GET_API_INFO.equals(command.name())) {
                return apiCatalogLookup.lookup(client, command.arguments());
            }

            McpEndpointCall endpoint = GenericMcpTools.EXECUTE_API.equals(command.name())
                    ? McpEndpointCall.from(command.arguments()) : null;
            if (endpoint == null) {
                return finish(client, command.name(), Map.of(), traceId, null, ToolCallOutcome.unknownTool());
            }
            return execute(client, endpoint, traceId);
        } catch (InvalidToolArgumentsException invalid) {
            return finish(client, command.name(), Map.of(), traceId, null,
                    ToolCallOutcome.invalidArguments(invalid.getMessage()));
        }
    }

    private ToolCallOutcome execute(McpClientIdentity client, McpEndpointCall endpoint, String traceId) {
        Optional<ToolExecution> snapshot = mcpEndpointReadAppService.getExecution(client, endpoint.endpointId());
        if (snapshot.isEmpty()) {
            return finish(client, GenericMcpTools.EXECUTE_API, Map.of(), traceId, null,
                    ToolCallOutcome.unavailableEndpoint());
        }

        ToolExecution execution = snapshot.orElseThrow();
        Map<String, Object> arguments = endpoint.arguments();
        ToolRequestDefinition definition = execution.tool();
        ToolCallOutcome outcome;
        try {
            BoundHttpRequest request = toolBindingService.bind(definition, arguments);
            outcome = downstreamCallService.call(execution.sourceId(), request, definition.callOptions());
        } catch (InvalidToolArgumentsException invalid) {
            outcome = ToolCallOutcome.invalidArguments(invalid.getMessage());
        } catch (IllegalArgumentException invalid) {
            outcome = ToolCallOutcome.invalidArguments();
        }
        return finish(client, execution.toolName(), arguments, traceId, execution, outcome);
    }

    private ToolCallOutcome finish(McpClientIdentity client, String name, Map<String, Object> arguments, String traceId,
            ToolExecution execution, ToolCallOutcome outcome) {
        String gateway = LogIdentifier.safe(client.gateway());
        ToolCallAuditService.Call call = new ToolCallAuditService.Call(traceId, gateway == null ? "[REDACTED]" : gateway,
                client.userId(), client.keyId(), execution == null ? null : execution.toolId(), LogIdentifier.safe(name));
        log.info("Tool call completed: gateway={}, userId={}, keyId={}, toolId={}, toolName={}, "
                        + "status={}, errorCode={}, downstreamStatus={}",
                gateway, call.userId(), call.keyId(), call.toolId(), execution == null ? null : call.toolName(),
                outcome.auditStatus(), outcome.errorCode(), outcome.downstreamStatus());
        toolCallAuditService.record(call, outcome, arguments,
                execution == null ? Set.of() : execution.sensitiveArguments());
        return outcome;
    }

    private static Map<String, Object> toolResult(Object id, String text, boolean isError) {
        return McpMessageResponse.resultReply(id,
                Map.of("content", List.of(Map.of("type", "text", "text", text)), "isError", isError));
    }

    /** 只将可公开的诊断字段编码为 JSON 字符串，写入工具结果的 content[].text。 */
    private String toolErrorText(ToolCallOutcome outcome) {
        ToolCallFailure failure = outcome.failure();
        Map<String, Object> detail = new LinkedHashMap<>();
        detail.put("code", failure.code());
        detail.put("message", failure.message());
        detail.put("retryable", failure.retryable());
        if (outcome.downstreamStatus() != null) {
            detail.put("httpStatus", outcome.downstreamStatus());
        }
        if (failure.timeoutMs() != null) {
            detail.put("timeoutMs", failure.timeoutMs());
        }
        if (failure.retryAfterSeconds() != null) {
            detail.put("retryAfterSeconds", failure.retryAfterSeconds());
        }
        if (!failure.invalidFields().isEmpty()) {
            detail.put("invalidFields", failure.invalidFields());
        }
        return mcpToolContentCodec.text(detail);
    }
}
