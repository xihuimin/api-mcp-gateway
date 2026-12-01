package cn.pear.ai.gateway.infrastructure.config.support;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * 按 OpenAPI 来源隔离的下游熔断策略。
 *
 * @param windowSize 统计窗口中的工具调用数
 * @param minimumCalls 计算失败率前需要的最少调用数
 * @param failureRate 触发熔断的失败百分比
 * @param openWait 熔断打开后等待探测的时长
 * @author LTWind
 * @date 2026/11/26
 */
@ConfigurationProperties("gateway.circuit-breaker")
public record CircuitBreakerProperties(
        @DefaultValue("10") int windowSize,
        @DefaultValue("5") int minimumCalls,
        @DefaultValue("50") float failureRate,
        @DefaultValue("30s") String openWait) {}
