package cn.pear.ai.gateway.infrastructure.redis.support;

import cn.pear.ai.gateway.infrastructure.config.support.RateLimitProperties;

import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;

import java.util.List;

public class ToolQuotaStore {
    private static final RedisScript<Long> ACQUIRE =
            RedisScript.of(new ClassPathResource("redis/acquire-tool-quota.lua"), Long.class);

    private final StringRedisTemplate stringRedisTemplate;
    private final String keyPrefix;

    public ToolQuotaStore(
            StringRedisTemplate stringRedisTemplate, RateLimitProperties rateLimitProperties) {
        String namespace = rateLimitProperties.namespace();
        if (!namespace.matches("[A-Za-z0-9_-]{1,64}")) {
            throw new IllegalArgumentException("Invalid tool quota namespace");
        }
        this.stringRedisTemplate = stringRedisTemplate;
        this.keyPrefix = "{mcp:tool-quota:" + namespace + "}:key:";
    }

    public Long acquire(long keyId, long limit) {
        return stringRedisTemplate.execute(
                ACQUIRE, List.of(keyPrefix + keyId), Long.toString(limit));
    }
}
