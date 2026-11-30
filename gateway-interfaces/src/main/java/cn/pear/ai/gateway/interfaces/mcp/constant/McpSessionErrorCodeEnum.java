package cn.pear.ai.gateway.interfaces.mcp.constant;

import org.springframework.http.HttpStatus;

/**
 * MCP 会话拒绝的 HTTP 状态。枚举名称用于被拦截的工具调用审计。
 *
 * @author LTWind
 * @date 2026/11/26
 */
public enum McpSessionErrorCodeEnum {
    /** 当前请求须携带会话标识。 */
    MCP_SESSION_REQUIRED(HttpStatus.BAD_REQUEST),
    /** 会话过期、已终止或与当前网关及凭据不匹配。 */
    MCP_SESSION_NOT_FOUND(HttpStatus.NOT_FOUND),
    /** 会话存储暂时不可用。 */
    MCP_SESSION_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE);

    private final HttpStatus httpStatus;

    McpSessionErrorCodeEnum(HttpStatus httpStatus) {
        this.httpStatus = httpStatus;
    }

    public HttpStatus httpStatus() {
        return httpStatus;
    }
}
