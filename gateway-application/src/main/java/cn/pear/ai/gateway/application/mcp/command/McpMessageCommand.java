package cn.pear.ai.gateway.application.mcp.command;

import cn.pear.ai.gateway.domain.mcp.model.valobj.McpClientIdentity;
import cn.pear.ai.gateway.domain.mcp.model.valobj.McpRequestPayload;

import java.util.Objects;

/**
 * 交给 MCP 消息用例的报文及其执行上下文。
 *
 * @param message 已在鉴权前通过结构校验的消息
 * @param client 本次请求已验证的客户端身份
 * @param sessionId 请求携带的会话标识，由消息用例核验归属，未携带时为 null
 * @author LTWind
 * @date 2026/12/02
 */
public record McpMessageCommand(McpRequestPayload.Message message, McpClientIdentity client, String sessionId) {
    public McpMessageCommand {
        Objects.requireNonNull(message, "message");
        Objects.requireNonNull(client, "client");
    }
}
