package cn.pear.ai.gateway.infrastructure.dao.projection.access;

/**
 * 联查有效凭据及获授权网关。
 *
 * @author LTWind
 * @date 2026/11/21
 */
public record GrantRow(
        long userId, long keyId, String gatewayName, String gatewayDesc, String serverVersion, Long rateLimitPerHour) {}
