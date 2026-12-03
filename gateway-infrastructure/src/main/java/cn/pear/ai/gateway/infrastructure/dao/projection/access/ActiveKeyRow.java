package cn.pear.ai.gateway.infrastructure.dao.projection.access;

/**
 * 已通过用户状态、凭据状态和有效期检查的凭据。
 *
 * @author LTWind
 * @date 2026/11/21
 */
public record ActiveKeyRow(long userId, long keyId, Long rateLimitPerHour) {}
