package cn.pear.ai.gateway.domain.access.model.valobj;

import java.time.LocalDateTime;

/**
 * 可展示的用户凭据摘要。
 *
 * @author LTWind
 * @date 2026/11/21
 */
public record ApiKeySummary(
        long id, String keyName, String keyPrefix, LocalDateTime expireTime, int status, Long rateLimitPerHour) {}
