package cn.pear.ai.gateway.application.mcp.constant;

import java.net.HttpURLConnection;

/**
 * MCP 会话校验的拒绝原因及对应的 HTTP 状态。
 *
 * @author LTWind
 * @date 2026/11/26
 */
public enum McpSessionErrorCodeEnum {
    /** 当前请求须携带会话标识。 */
    MCP_SESSION_REQUIRED(HttpURLConnection.HTTP_BAD_REQUEST),
    /** 会话过期、已终止或与当前网关及凭据不匹配。 */
    MCP_SESSION_NOT_FOUND(HttpURLConnection.HTTP_NOT_FOUND),
    /** 会话存储暂时不可用。 */
    MCP_SESSION_UNAVAILABLE(HttpURLConnection.HTTP_UNAVAILABLE);

    private final int httpStatus;

    McpSessionErrorCodeEnum(int httpStatus) {
        this.httpStatus = httpStatus;
    }

    public int httpStatus() {
        return httpStatus;
    }
}
