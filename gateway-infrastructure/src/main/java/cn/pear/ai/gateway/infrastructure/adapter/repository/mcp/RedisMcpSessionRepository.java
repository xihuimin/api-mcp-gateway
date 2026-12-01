package cn.pear.ai.gateway.infrastructure.adapter.repository.mcp;

import cn.pear.ai.gateway.domain.mcp.adapter.repository.McpSessionRepository;
import cn.pear.ai.gateway.domain.support.constant.BizErrorCodeEnum;
import cn.pear.ai.gateway.domain.support.exception.BizException;
import cn.pear.ai.gateway.infrastructure.config.mcp.McpTransportProperties;
import cn.pear.ai.gateway.infrastructure.redis.mcp.McpSessionStore;

import lombok.extern.slf4j.Slf4j;

import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Repository;

import java.util.UUID;
import java.util.function.Supplier;

/**
 * 使用 Redis 的过期键保存可由多个网关实例访问的 MCP 会话。
 *
 * @author LTWind
 * @date 2026/11/25
 */
@Repository
@Slf4j
public class RedisMcpSessionRepository implements McpSessionRepository {
    private final McpSessionStore store;

    public RedisMcpSessionRepository(StringRedisTemplate redis, McpTransportProperties properties) {
        this.store = new McpSessionStore(redis, properties);
    }

    @Override
    public void create(String gateway, long keyId, UUID sessionId) {
        execute(() -> {
            store.create(gateway, keyId, sessionId);
            return null;
        });
    }

    @Override
    public boolean exists(String gateway, long keyId, UUID sessionId) {
        return execute(() -> store.exists(gateway, keyId, sessionId));
    }

    @Override
    public boolean delete(String gateway, long keyId, UUID sessionId) {
        return execute(() -> store.delete(gateway, keyId, sessionId));
    }

    private static <T> T execute(Supplier<T> command) {
        try {
            return command.get();
        } catch (DataAccessException unavailable) {
            log.warn("MCP session store unavailable: exception={}", unavailable.getClass().getSimpleName());
            throw new BizException(BizErrorCodeEnum.MCP_SESSION_UNAVAILABLE, unavailable);
        }
    }
}
