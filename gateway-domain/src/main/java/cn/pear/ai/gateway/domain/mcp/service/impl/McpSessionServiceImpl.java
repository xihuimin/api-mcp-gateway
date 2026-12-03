package cn.pear.ai.gateway.domain.mcp.service.impl;

import cn.pear.ai.gateway.domain.mcp.adapter.repository.McpSessionRepository;
import cn.pear.ai.gateway.domain.mcp.service.McpSessionService;
import org.springframework.stereotype.Service;

import java.util.UUID;

/**
 * 管理逐请求鉴权通过后的 MCP 会话生命周期。
 *
 * @author LTWind
 * @date 2026/11/25
 */
@Service
public class McpSessionServiceImpl implements McpSessionService {
    private final McpSessionRepository mcpSessionRepository;

    public McpSessionServiceImpl(McpSessionRepository mcpSessionRepository) {
        this.mcpSessionRepository = mcpSessionRepository;
    }

    @Override
    public String open(String gateway, long keyId) {
        UUID id = UUID.randomUUID();
        mcpSessionRepository.create(gateway, keyId, id);
        return id.toString();
    }

    @Override
    public boolean active(String gateway, long keyId, String sessionId) {
        UUID id = parse(sessionId);
        return id != null && mcpSessionRepository.exists(gateway, keyId, id);
    }

    @Override
    public boolean close(String gateway, long keyId, String sessionId) {
        UUID id = parse(sessionId);
        return id != null && mcpSessionRepository.delete(gateway, keyId, id);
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
