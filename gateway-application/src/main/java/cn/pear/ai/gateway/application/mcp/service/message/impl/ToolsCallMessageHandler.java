package cn.pear.ai.gateway.application.mcp.service.message.impl;

import cn.pear.ai.gateway.application.mcp.command.McpMessageCommand;
import cn.pear.ai.gateway.application.mcp.constant.McpMethodEnum;
import cn.pear.ai.gateway.application.mcp.service.message.McpMessageHandler;
import cn.pear.ai.gateway.application.support.logging.TraceConstants;
import cn.pear.ai.gateway.domain.mcp.model.valobj.McpClientIdentity;
import cn.pear.ai.gateway.domain.mcp.model.valobj.McpMessageResponse;
import cn.pear.ai.gateway.domain.mcp.model.valobj.McpRequestPayload;
import cn.pear.ai.gateway.domain.mcp.model.valobj.McpToolCall;
import cn.pear.ai.gateway.domain.protocol.model.valobj.ToolExecution;
import cn.pear.ai.gateway.domain.protocol.model.valobj.ToolRequestDefinition;
import cn.pear.ai.gateway.domain.protocol.service.ToolBindingService;
import cn.pear.ai.gateway.domain.support.adapter.port.DownstreamHttpPort;
import cn.pear.ai.gateway.domain.support.model.valobj.BoundHttpRequest;
import cn.pear.ai.gateway.domain.support.model.valobj.CallToolStatusEnum;
import cn.pear.ai.gateway.domain.support.model.valobj.DownstreamResult;
import cn.pear.ai.gateway.domain.support.model.valobj.ToolCallFailure;
import cn.pear.ai.gateway.domain.support.model.valobj.ToolCallOutcome;
import cn.pear.ai.gateway.domain.support.policy.LogIdentifier;
import cn.pear.ai.gateway.domain.support.service.ToolCallAuditService;
import cn.pear.ai.gateway.domain.support.service.ToolCallQuotaService;

import com.fasterxml.jackson.databind.ObjectMapper;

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

    private final ObjectMapper objectMapper;
    private final ToolCallQuotaService toolCallQuotaService;
    private final ToolBindingService toolBindingService;
    private final DownstreamHttpPort downstreamHttpPort;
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
     * 按授权网关加载工具，校验参数并记录下游调用结果。
     *
     * @param client 已通过逐请求校验的客户端身份
     * @param command 当前用例的输入命令
     * @return 工具执行或参数校验结果
     */
    public ToolCallOutcome callTool(McpClientIdentity client, McpToolCall command) {
        String traceId = MDC.get(TraceConstants.TRACE_ID_MDC_KEY);
        // 先读取当前网关的执行快照，结束读事务后再访问额度存储和下游。
        Optional<ToolExecution> snapshot = toolBindingService.findExecution(client.gateway(), command.name());
        if (snapshot.isEmpty()) {
            return finish(client, command, traceId, null, ToolCallOutcome.unknownTool());
        }

        ToolExecution execution = snapshot.get();
        // 未发布的工具不消耗额度，已发布的工具在扣额后才开始绑定和执行。
        Optional<ToolCallOutcome> rejection = toolCallQuotaService.acquire(client.keyId(), client.rateLimitPerHour());
        if (rejection.isPresent()) {
            return finish(client, command, traceId, execution, rejection.get());
        }
        ToolRequestDefinition definition = execution.tool();
        ToolCallOutcome outcome;
        try {
            BoundHttpRequest request = toolBindingService.bind(definition, command.arguments());
            DownstreamResult response = downstreamHttpPort.send(execution.sourceId(), request, definition.callOptions());
            outcome = ToolCallOutcome.fromDownstream(response);
        } catch (IllegalArgumentException invalid) {
            outcome = ToolCallOutcome.invalidArguments();
        }
        return finish(client, command, traceId, execution, outcome);
    }

    private ToolCallOutcome finish(McpClientIdentity client, McpToolCall command, String traceId,
            ToolExecution execution, ToolCallOutcome outcome) {
        String gateway = LogIdentifier.safe(client.gateway());
        ToolCallAuditService.Call call = new ToolCallAuditService.Call(traceId, gateway == null ? "[REDACTED]" : gateway,
                client.userId(), client.keyId(), execution == null ? null : execution.toolId(),
                LogIdentifier.safe(command.name()));
        log.info("Tool call completed: gateway={}, userId={}, keyId={}, toolId={}, toolName={}, "
                        + "status={}, errorCode={}, downstreamStatus={}",
                gateway, call.userId(), call.keyId(), call.toolId(), execution == null ? null : call.toolName(),
                outcome.auditStatus(), outcome.errorCode(), outcome.downstreamStatus());
        toolCallAuditService.record(call, outcome, command.arguments(),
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
        return objectMapper.valueToTree(detail).toString();
    }
}
