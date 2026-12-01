package cn.pear.ai.gateway.domain.mcp.adapter.repository;

import java.util.UUID;

/**
 * 保存按网关和 API Key 隔离的 MCP 会话。
 *
 * @author LTWind
 * @date 2026/11/25
 */
public interface McpSessionRepository {
    /**
     * 开始保存会话并设置其有效期。
     *
     * @param gateway 已授权的网关标识
     * @param keyId 已验证的 API Key 标识
     * @param sessionId 服务端生成的会话标识
     */
    void create(String gateway, long keyId, UUID sessionId);

    /**
     * 检查会话是否仍处于有效期内。
     *
     * @param gateway 本次请求的网关标识
     * @param keyId 本次请求验证通过的 API Key 标识
     * @param sessionId 客户端提供的会话标识
     * @return 当前网关与 Key 是否持有有效会话
     */
    boolean exists(String gateway, long keyId, UUID sessionId);

    /**
     * 终止当前网关与 Key 持有的会话。
     *
     * @param gateway 本次请求的网关标识
     * @param keyId 本次请求验证通过的 API Key 标识
     * @param sessionId 客户端提供的会话标识
     * @return 是否实际删除了会话
     */
    boolean delete(String gateway, long keyId, UUID sessionId);
}
