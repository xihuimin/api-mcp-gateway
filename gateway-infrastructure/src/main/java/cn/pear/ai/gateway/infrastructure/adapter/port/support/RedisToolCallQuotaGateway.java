package cn.pear.ai.gateway.infrastructure.adapter.port.support;

import cn.pear.ai.gateway.domain.support.adapter.port.ToolCallQuotaGateway;
import cn.pear.ai.gateway.domain.support.constant.BizErrorCodeEnum;
import cn.pear.ai.gateway.domain.support.exception.BizException;
import cn.pear.ai.gateway.domain.support.model.valobj.ToolCallQuotaDefaults;
import cn.pear.ai.gateway.infrastructure.config.support.RateLimitProperties;
import cn.pear.ai.gateway.infrastructure.redis.support.ToolQuotaStore;

import lombok.extern.slf4j.Slf4j;

import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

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
    private final ToolQuotaStore store;
    private final ToolCallQuotaDefaults toolCallQuotaDefaults;

    public RedisToolCallQuotaGateway(StringRedisTemplate redis, RateLimitProperties properties, ToolCallQuotaDefaults toolCallQuotaDefaults) {
        this.store = new ToolQuotaStore(redis, properties);
        this.toolCallQuotaDefaults = toolCallQuotaDefaults;
    }

    @Override
    public OptionalLong tryAcquire(long keyId, Long keyLimitPerHour) {
        long keyLimit = toolCallQuotaDefaults.limitFor(keyLimitPerHour);
        Long retryAfter;
        try {
            retryAfter = store.acquire(keyId, keyLimit);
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
