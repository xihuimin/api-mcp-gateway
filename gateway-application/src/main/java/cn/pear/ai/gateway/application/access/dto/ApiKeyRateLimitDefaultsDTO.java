package cn.pear.ai.gateway.application.access.dto;

/**
 * 向管理端展示当前部署的 API Key 默认小时额度。
 *
 * @author LTWind
 * @date 2026/11/25
 */
public record ApiKeyRateLimitDefaultsDTO(long keyPerHour) {}
