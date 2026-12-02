package cn.pear.ai.gateway.domain.mcp.model.valobj;

import cn.pear.ai.gateway.domain.mcp.constant.McpProtocolConstants;

import java.net.HttpURLConnection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Streamable HTTP 的分发结果，传输层按协商的媒体类型写出正文。
 *
 * @param httpStatus 已确定的 HTTP 状态码
 * @param reply 完整的 JSON-RPC 回复，空响应时为 null
 * @param headers 该次分发产生的响应头，初始化成功时包含会话标识
 * @author LTWind
 * @date 2026/12/01
 */
public record McpMessageResponse(int httpStatus, Map<String, Object> reply, Map<String, String> headers) {
    /** 无法解码 JSON 时的固定回复，请求 id 为 null。 */
    public static final Map<String, Object> PARSE_ERROR_REPLY = errorReply(null, -32700, "Parse error");

    /** 为成功结果补齐 JSON-RPC 版本与原请求 id。 */
    public static Map<String, Object> resultReply(Object id, Object result) {
        return Map.of("jsonrpc", McpProtocolConstants.JSON_RPC_VERSION, "id", id, "result", result);
    }

    /**
     * 按请求 id 和协议错误生成只读的 JSON-RPC 回复。
     *
     * @param id 原请求标识，无法识别时为 null
     * @param code JSON-RPC 错误码
     * @param message 可向客户端公开的错误说明
     * @return 保留 id 字段的错误回复
     */
    public static Map<String, Object> errorReply(Object id, int code, String message) {
        // 请求无法识别时 JSON-RPC 要求响应中显式带有 id: null。
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("jsonrpc", McpProtocolConstants.JSON_RPC_VERSION);
        response.put("id", id);
        response.put("error", Map.of("code", code, "message", message));
        return Collections.unmodifiableMap(response);
    }

    public McpMessageResponse {
        headers = Map.copyOf(headers);
    }

    public static McpMessageResponse reply(Map<String, Object> body) {
        return new McpMessageResponse(HttpURLConnection.HTTP_OK, body, Map.of());
    }

    public static McpMessageResponse empty(int httpStatus) {
        return new McpMessageResponse(httpStatus, null, Map.of());
    }
}
