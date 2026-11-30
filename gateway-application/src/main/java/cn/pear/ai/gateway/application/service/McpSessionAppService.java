package cn.pear.ai.gateway.application.service;

import cn.pear.ai.gateway.application.dto.McpClientIdentityDTO;
import cn.pear.ai.gateway.domain.repository.McpSessionRepository;

import org.springframework.stereotype.Service;

import java.util.UUID;

/**
 * 管理逐请求鉴权通过后的 MCP 会话生命周期。
 *
 * @author LTWind
 * @date 2026/11/25
 */
@Service
public class McpSessionAppService {
    private final McpSessionRepository mcpSessionRepository;

    public McpSessionAppService(McpSessionRepository mcpSessionRepository) {
        this.mcpSessionRepository = mcpSessionRepository;
    }

    /**
     * 为成功完成初始化的客户端分配会话。
     *
     * @param client 已通过本次请求鉴权的客户端
     * @return 客户端后续请求需要携带的会话标识
     */
    public String open(McpClientIdentityDTO client) {
        UUID id = UUID.randomUUID();
        mcpSessionRepository.create(client.gateway(), client.keyId(), id);
        return id.toString();
    }

    /**
     * 检查当前客户端持有的会话。
     *
     * @param client 已通过本次请求鉴权的客户端
     * @param sessionId 客户端携带的会话标识
     * @return 会话是否有效且属于当前网关和 Key
     */
    public boolean active(McpClientIdentityDTO client, String sessionId) {
        UUID id = parse(sessionId);
        return id != null && mcpSessionRepository.exists(client.gateway(), client.keyId(), id);
    }

    /**
     * 终止当前客户端持有的会话。
     *
     * @param client 已通过本次请求鉴权的客户端
     * @param sessionId 客户端携带的会话标识
     * @return 是否实际终止了有效会话
     */
    public boolean close(McpClientIdentityDTO client, String sessionId) {
        UUID id = parse(sessionId);
        return id != null && mcpSessionRepository.delete(client.gateway(), client.keyId(), id);
    }

    private static UUID parse(String value) {
        if (value == null || value.length() != 36) {
            return null;
        }
        try {
            UUID id = UUID.fromString(value);
            // Java 会接受部分非规范 UUID 表示。会话头必须与下发的原值完全一致。
            return id.toString().equals(value) ? id : null;
        } catch (IllegalArgumentException invalid) {
            return null;
        }
    }
}
