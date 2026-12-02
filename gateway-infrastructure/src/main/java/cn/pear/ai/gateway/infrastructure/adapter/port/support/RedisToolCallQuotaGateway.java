package cn.pear.ai.gateway.infrastructure.adapter.port.support;

import cn.pear.ai.gateway.domain.support.adapter.port.ToolCallQuotaGateway;
import cn.pear.ai.gateway.domain.support.constant.BizErrorCodeEnum;
import cn.pear.ai.gateway.domain.support.exception.BizException;
import cn.pear.ai.gateway.domain.support.model.valobj.ToolCallQuotaDefaults;
import cn.pear.ai.gateway.infrastructure.config.support.RateLimitProperties;

import lombok.extern.slf4j.Slf4j;

import org.springframework.core.io.ClassPathResource;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.OptionalLong;

/**
 * 在 Redis 中原子检查并更新 API Key 的小时计数。
 *
 * @author LTWind
 * @date 2026/11/25
 */
@Component
@Slf4j
public class RedisToolCallQuotaGateway implements ToolCallQuotaGateway {
    private static final RedisScript<Long> ACQUIRE =
            RedisScript.of(new ClassPathResource("redis/acquire-tool-quota.lua"), Long.class);

    private final StringRedisTemplate stringRedisTemplate;
    private final String keyPrefix;
    private final ToolCallQuotaDefaults toolCallQuotaDefaults;

    public RedisToolCallQuotaGateway(
            StringRedisTemplate stringRedisTemplate,
            RateLimitProperties rateLimitProperties,
            ToolCallQuotaDefaults toolCallQuotaDefaults) {
        String namespace = rateLimitProperties.namespace();
        if (!namespace.matches("[A-Za-z0-9_-]{1,64}")) {
            throw new IllegalArgumentException("Invalid tool quota namespace");
        }
        this.stringRedisTemplate = stringRedisTemplate;
        this.keyPrefix = "{mcp:tool-quota:" + namespace + "}:key:";
        this.toolCallQuotaDefaults = toolCallQuotaDefaults;
    }

    @Override
    public OptionalLong tryAcquire(long keyId, Long keyLimitPerHour) {
        long keyLimit = toolCallQuotaDefaults.limitFor(keyLimitPerHour);
        Long retryAfter;
        try {
            retryAfter = stringRedisTemplate.execute(ACQUIRE, List.of(keyPrefix + keyId), Long.toString(keyLimit));
        } catch (DataAccessException unavailable) {
            log.warn("Tool call quota unavailable: exception={}", unavailable.getClass().getSimpleName());
            throw new BizException(BizErrorCodeEnum.TOOL_QUOTA_UNAVAILABLE, unavailable);
        }
        if (retryAfter == null) {
            throw new BizException(BizErrorCodeEnum.TOOL_QUOTA_UNAVAILABLE);
        }
        return retryAfter == 0 ? OptionalLong.empty() : OptionalLong.of(retryAfter);
    }
}
