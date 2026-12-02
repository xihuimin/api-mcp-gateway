package cn.pear.ai.gateway.domain.mcp.service;

/**
 * 管理逐请求鉴权通过后的 MCP 会话生命周期。
 *
 * @author LTWind
 * @date 2026/11/25
 */
public interface McpSessionService {
    /**
     * 为成功完成初始化的客户端分配会话。
     *
     * @param gateway 本次请求已授权的网关标识
     * @param keyId 本次请求通过校验的 Key 标识
     * @return 客户端后续请求需要携带的会话标识
     */
    String open(String gateway, long keyId);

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
