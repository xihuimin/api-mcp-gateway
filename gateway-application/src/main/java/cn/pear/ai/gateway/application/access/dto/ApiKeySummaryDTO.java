package cn.pear.ai.gateway.application.access.dto;

import java.time.LocalDateTime;

/**
 * 管理端可读取的凭据元数据。
 *
 * @param rateLimitPerHour 用户设置的小时额度，空值表示使用部署默认额度
 * @param effectiveRateLimitPerHour 当前实际执行的小时额度
 * @author LTWind
 * @date 2026/11/21
 */
public record ApiKeySummaryDTO(
        long id,
        String name,
        String prefix,
        LocalDateTime expireTime,
        int status,
        Long rateLimitPerHour,
        long effectiveRateLimitPerHour) {}
