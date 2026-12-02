package cn.pear.ai.gateway.application.mcp.service;

/**
 * 管理客户端在已授权网关下的 MCP 会话生命周期。
 *
 * @author LTWind
 * @date 2026/12/02
 */
public interface McpSessionAppService {

    /**
     * 检查当前客户端持有的会话。
     *
     * @param gateway 本次请求已授权的网关标识
     * @param keyId 本次请求通过校验的 Key 标识
     * @param sessionId 客户端携带的会话标识
     * @return 会话是否有效且属于当前网关和 Key
     */
    boolean active(String gateway, long keyId, String sessionId);

    /**
     * 终止当前客户端持有的会话。
     *
     * @param gateway 本次请求已授权的网关标识
     * @param keyId 本次请求通过校验的 Key 标识
     * @param sessionId 客户端携带的会话标识
     * @return 是否实际终止了有效会话
     */
    boolean close(String gateway, long keyId, String sessionId);
}
