package cn.pear.ai.gateway.infrastructure.config.support;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.util.Objects;

/**
 * API Key 小时额度和 Redis 限流键空间的部署配置。
 *
 * @param namespace 共用 Redis 时区分独立部署的命名空间
 * @param keyPerHour 未自定义额度的 API Key 使用的小时上限
 * @author LTWind
 * @date 2026/11/26
 */
@ConfigurationProperties("gateway.rate-limit")
public record RateLimitProperties(@DefaultValue("default") String namespace, Long keyPerHour) {
    public RateLimitProperties {
        Objects.requireNonNull(keyPerHour, "gateway.rate-limit.key-per-hour is required");
    }
}
