package cn.pear.ai.gateway.infrastructure.redis.mcp;

import cn.pear.ai.gateway.infrastructure.config.mcp.McpTransportProperties;

import org.springframework.boot.convert.DurationStyle;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.time.Duration;
import java.util.UUID;

public class McpSessionStore {
    private final StringRedisTemplate stringRedisTemplate;
    private final Duration ttl;

    public McpSessionStore(
            StringRedisTemplate stringRedisTemplate,
            McpTransportProperties mcpTransportProperties) {
        this.stringRedisTemplate = stringRedisTemplate;
        this.ttl = DurationStyle.detectAndParse(mcpTransportProperties.sessionTtl());
        if (this.ttl.compareTo(Duration.ofMillis(1)) < 0) {
            throw new IllegalArgumentException("MCP session TTL must be at least one millisecond");
        }
    }

    public void create(String gateway, long keyId, UUID id) {
        stringRedisTemplate.opsForValue().set(key(gateway, keyId, id), "1", ttl);
    }

    public boolean exists(String gateway, long keyId, UUID id) {
        return Boolean.TRUE.equals(stringRedisTemplate.hasKey(key(gateway, keyId, id)));
    }

    public boolean delete(String gateway, long keyId, UUID id) {
        return Boolean.TRUE.equals(stringRedisTemplate.delete(key(gateway, keyId, id)));
    }

    private static String key(String gateway, long keyId, UUID sessionId) {
        // Redis 键包含网关和已验证的 Key ID，查询与删除都作用于同一授权范围。
        return "mcp:session:" + gateway + ":" + keyId + ":" + sessionId;
    }
}
