package cn.pear.ai.gateway.infrastructure.adapter.repository.mcp;

import cn.pear.ai.gateway.domain.mcp.adapter.repository.McpSessionRepository;
import cn.pear.ai.gateway.domain.support.constant.BizErrorCodeEnum;
import cn.pear.ai.gateway.domain.support.exception.BizException;
import cn.pear.ai.gateway.infrastructure.config.mcp.McpTransportProperties;

import lombok.extern.slf4j.Slf4j;

import org.springframework.boot.convert.DurationStyle;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Repository;

import java.time.Duration;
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
    private final StringRedisTemplate stringRedisTemplate;
    private final Duration ttl;

    public RedisMcpSessionRepository(
            StringRedisTemplate stringRedisTemplate,
            McpTransportProperties mcpTransportProperties) {
        this.stringRedisTemplate = stringRedisTemplate;
        this.ttl = DurationStyle.detectAndParse(mcpTransportProperties.sessionTtl());
        if (this.ttl.compareTo(Duration.ofMillis(1)) < 0) {
            throw new IllegalArgumentException("MCP session TTL must be at least one millisecond");
        }
    }

    @Override
    public void create(String gateway, long keyId, UUID sessionId) {
        execute(() -> {
            // 会话值和过期时间在同一次写入中设置，读取时保持原到期时间。
            stringRedisTemplate.opsForValue().set(key(gateway, keyId, sessionId), "1", ttl);
            return null;
        });
    }

    @Override
    public boolean exists(String gateway, long keyId, UUID sessionId) {
        return Boolean.TRUE.equals(execute(() -> stringRedisTemplate.hasKey(key(gateway, keyId, sessionId))));
    }

    @Override
    public boolean delete(String gateway, long keyId, UUID sessionId) {
        return Boolean.TRUE.equals(execute(() -> stringRedisTemplate.delete(key(gateway, keyId, sessionId))));
    }

    private static String key(String gateway, long keyId, UUID sessionId) {
        // Redis 键包含网关和已验证的 Key ID，查询与删除都作用于同一授权范围。
        return "mcp:session:" + gateway + ":" + keyId + ":" + sessionId;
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
