package cn.pear.ai.gateway.domain.mcp.model.valobj;

import cn.pear.ai.gateway.domain.mcp.constant.McpProtocolConstants;

import java.math.BigInteger;
import java.net.HttpURLConnection;
import java.util.Map;

/**
 * 单个 JSON-RPC 对象的解析结果，供传输入口在鉴权前检查。
 *
 * @param message 通过结构校验的请求或通知，校验失败时为空
 * @param rejection 应立即返回的协议结果，校验通过时为空
 * @author LTWind
 * @date 2026/12/01
 */
public record McpRequestPayload(Message message, McpMessageResponse rejection) {
    private static final Map<String, Object> INVALID_REQUEST = McpMessageResponse.errorReply(null, -32600, "Invalid JSON-RPC request");
    public static final McpRequestPayload PARSE_ERROR = rejected(McpMessageResponse.PARSE_ERROR_REPLY);

    /**
     * 通过 JSON-RPC 校验的单条消息。没有 id 的消息为通知。
     *
     * @param id 请求标识
     * @param method MCP 方法名
     * @param toolCall 已解析的 tools/call 调用参数，工具名或实参无效时为空，交由工具处理器记录拒绝原因
     */
    public record Message(Object id, String method, McpToolCall toolCall) {}

    /**
     * 校验单个 JSON-RPC 对象的信封及方法参数，保留工具参数错误供鉴权后审计。
     *
     * @param value 解码得到的 JSON 值
     * @return 待分发的消息或协议错误
     */
    public static McpRequestPayload fromJson(Object value) {
        if (!(value instanceof Map<?, ?> message)) {
            return rejected(INVALID_REQUEST);
        }
        if (McpProtocolConstants.JSON_RPC_VERSION.equals(message.get("jsonrpc")) && message.containsKey("id")
                && !message.containsKey("method") && (message.containsKey("result") || message.containsKey("error"))) {
            // 服务端收到客户端的响应对象时返回空的 HTTP 400，避免对一个响应再次发送 JSON-RPC 回复。
            return new McpRequestPayload(null, McpMessageResponse.empty(HttpURLConnection.HTTP_BAD_REQUEST));
        }
        Object id = message.get("id");
        if (!McpProtocolConstants.JSON_RPC_VERSION.equals(message.get("jsonrpc")) || !(message.get("method") instanceof String method)
                || method.isBlank() || (message.containsKey("id") && !validId(id))) {
            return rejected(INVALID_REQUEST);
        }
        Object rawParams = message.containsKey("params") ? message.get("params") : Map.of();
        if (!(rawParams instanceof Map<?, ?> params)) {
            return rejected(id == null ? INVALID_REQUEST : McpMessageResponse.errorReply(id, -32602, "params must be an object"));
        }
        McpToolCall toolCall = null;
        if (id != null && McpProtocolConstants.INITIALIZE_METHOD.equals(method) && !(params.get("protocolVersion") instanceof String)) {
            return rejected(McpMessageResponse.errorReply(id, -32602, "protocolVersion is required"));
        }
        if (id != null && McpProtocolConstants.CALL_TOOL_METHOD.equals(method)) {
            toolCall = McpToolCall.fromParams(params).orElse(null);
        }
        return new McpRequestPayload(new Message(id, method, toolCall), null);
    }

    private static boolean validId(Object id) {
        return id instanceof String || id instanceof Integer || id instanceof Long || id instanceof BigInteger
                || id instanceof Short || id instanceof Byte;
    }

    private static McpRequestPayload rejected(Map<String, Object> reply) {
        return new McpRequestPayload(null, McpMessageResponse.reply(reply));
    }
}
