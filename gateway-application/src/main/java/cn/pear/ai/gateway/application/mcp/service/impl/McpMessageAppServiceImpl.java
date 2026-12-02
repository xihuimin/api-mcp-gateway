package cn.pear.ai.gateway.application.mcp.service.impl;

import cn.pear.ai.gateway.application.mcp.command.McpMessageCommand;
import cn.pear.ai.gateway.application.mcp.constant.McpSessionErrorCodeEnum;
import cn.pear.ai.gateway.application.mcp.service.McpMessageAppService;
import cn.pear.ai.gateway.application.mcp.service.message.McpMessageHandler;
import cn.pear.ai.gateway.application.support.logging.TraceConstants;
import cn.pear.ai.gateway.domain.mcp.constant.McpProtocolConstants;
import cn.pear.ai.gateway.domain.mcp.model.valobj.McpClientIdentity;
import cn.pear.ai.gateway.domain.mcp.model.valobj.McpMessageResponse;
import cn.pear.ai.gateway.domain.mcp.model.valobj.McpRequestPayload;
import cn.pear.ai.gateway.domain.mcp.service.McpSessionService;
import cn.pear.ai.gateway.domain.support.constant.BizErrorCodeEnum;
import cn.pear.ai.gateway.domain.support.exception.BizException;
import cn.pear.ai.gateway.domain.support.service.ToolCallAuditService;

import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.stereotype.Service;

import java.net.HttpURLConnection;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 核验会话，并将单条消息交给其 MCP 方法对应的处理器。
 *
 * @author LTWind
 * @date 2026/12/02
 */
@Slf4j
@Service
public class McpMessageAppServiceImpl implements McpMessageAppService {
    private final McpSessionService mcpSessionService;
    private final ToolCallAuditService toolCallAuditService;
    private final Map<String, McpMessageHandler> handlers;

    public McpMessageAppServiceImpl(McpSessionService mcpSessionService, List<McpMessageHandler> messageHandlers,
            ToolCallAuditService toolCallAuditService) {
        this.toolCallAuditService = toolCallAuditService;
        this.mcpSessionService = mcpSessionService;
        // 用报文里的方法名建表，如果两个处理器声明同一方法，启动时就会报错。
        this.handlers = messageHandlers.stream().collect(Collectors.toUnmodifiableMap(
                handler -> handler.method().getValue(), Function.identity()));
    }

    @Override
    public McpMessageResponse handleMessage(McpMessageCommand command) {
        McpClientIdentity client = command.client();
        McpRequestPayload.Message message = command.message();
        String sessionId = command.sessionId();

        // 初始化可以不带会话，凡是携带会话的消息，都先核验会话是否属于当前网关和 Key。
        if (sessionId == null && !McpProtocolConstants.INITIALIZE_METHOD.equals(message.method())) {
            return rejectSession(command, McpSessionErrorCodeEnum.MCP_SESSION_REQUIRED);
        }
        try {
            if (sessionId != null && !mcpSessionService.active(client.gateway(), client.keyId(), sessionId)) {
                return rejectSession(command, McpSessionErrorCodeEnum.MCP_SESSION_NOT_FOUND);
            }
        } catch (BizException unavailable) {
            if (unavailable.errorCode() != BizErrorCodeEnum.MCP_SESSION_UNAVAILABLE) {
                throw unavailable;
            }
            return rejectSession(command, McpSessionErrorCodeEnum.MCP_SESSION_UNAVAILABLE);
        }

        McpMessageHandler handler = handlers.get(message.method());
        if (message.id() == null && (handler == null || !handler.acceptsNotifications())) {
            return McpMessageResponse.empty(HttpURLConnection.HTTP_ACCEPTED);
        }
        if (handler == null) {
            return McpMessageResponse.reply(McpMessageResponse.errorReply(message.id(), -32601, "Method not found"));
        }
        return handler.handle(command);
    }

    /**
     * 记录鉴权阶段被拦截的工具调用。
     *
     * @param message 已解码的 MCP 消息
     * @param gateway 客户端请求的网关标识
     * @param denied 鉴权失败的原因及已识别的身份
     */
    @Override
    public void auditAuthorizationFailure(McpRequestPayload.Message message, String gateway, BizException denied) {
        if (McpProtocolConstants.CALL_TOOL_METHOD.equals(message.method()) && denied.errorCode().isAccessFailure()) {
            log.info("MCP tool call rejected: reason={}", denied.errorCode());
            toolCallAuditService.recordBlocked(MDC.get(TraceConstants.TRACE_ID_MDC_KEY), gateway,
                    denied.userId(), denied.keyId(), denied.errorCode().name());
        }
    }

    /**
     * 记录被会话校验拦截的工具调用，并返回对应的 HTTP 状态。
     *
     * @param command 本次调用的消息及已鉴权的客户端
     * @param reason 供审计查询使用的稳定原因码
     * @return 不含消息正文的会话错误响应
     */
    private McpMessageResponse rejectSession(McpMessageCommand command, McpSessionErrorCodeEnum reason) {
        log.info("MCP session rejected: reason={}", reason);
        if (McpProtocolConstants.CALL_TOOL_METHOD.equals(command.message().method())) {
            McpClientIdentity client = command.client();
            toolCallAuditService.recordBlocked(MDC.get(TraceConstants.TRACE_ID_MDC_KEY), client.gateway(),
                    client.userId(), client.keyId(), reason.name());
        }
        return McpMessageResponse.empty(reason.httpStatus());
    }
}
