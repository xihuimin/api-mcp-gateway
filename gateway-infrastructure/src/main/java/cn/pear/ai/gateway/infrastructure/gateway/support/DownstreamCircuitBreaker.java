package cn.pear.ai.gateway.infrastructure.gateway.support;

import cn.pear.ai.gateway.domain.support.model.valobj.DownstreamFailure;
import cn.pear.ai.gateway.domain.support.model.valobj.DownstreamFailureCodeEnum;
import cn.pear.ai.gateway.domain.support.model.valobj.DownstreamResult;
import cn.pear.ai.gateway.infrastructure.config.support.CircuitBreakerProperties;

import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;

import org.springframework.boot.convert.DurationStyle;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.List;
import java.util.function.Supplier;

/**
 * 在单个网关进程内按 OpenAPI 规范来源隔离下游故障。
 *
 * @author LTWind
 * @date 2026/11/25
 */
@Component
class DownstreamCircuitBreaker {
    private final CircuitBreakerRegistry breakers;

    DownstreamCircuitBreaker(CircuitBreakerProperties circuitBreakerProperties) {
        if (circuitBreakerProperties.minimumCalls() > circuitBreakerProperties.windowSize()) {
            throw new IllegalArgumentException("Circuit breaker minimum calls must fit in the window");
        }
        breakers = CircuitBreakerRegistry.of(CircuitBreakerConfig.custom()
                .slidingWindowSize(circuitBreakerProperties.windowSize())
                .minimumNumberOfCalls(circuitBreakerProperties.minimumCalls())
                .failureRateThreshold(circuitBreakerProperties.failureRate())
                // 熔断以失败率判断，耗时由下游请求的超时配置处理。
                .slowCallDurationThreshold(Duration.ofNanos(Long.MAX_VALUE))
                .waitDurationInOpenState(DurationStyle.detectAndParse(circuitBreakerProperties.openWait()))
                .automaticTransitionFromOpenToHalfOpenEnabled(true)
                .permittedNumberOfCallsInHalfOpenState(1)
                .recordResult(result -> isDownstreamFailure((DownstreamResult) result))
                .build());
    }

    DownstreamResult execute(long sourceId, Supplier<DownstreamResult> downstream) {
        try {
            return breakers.circuitBreaker(Long.toString(sourceId)).executeSupplier(downstream);
        } catch (CallNotPermittedException open) {
            return new DownstreamResult(null, null,
                    new DownstreamFailure(
                            DownstreamFailureCodeEnum.DOWNSTREAM_CIRCUIT_OPEN, true, null, null, List.of()));
        }
    }

    private static boolean isDownstreamFailure(DownstreamResult result) {
        if (result.httpStatus() != null && result.httpStatus() >= 500 && result.httpStatus() <= 599) {
            return true;
        }
        if (result.failure() == null) {
            return false;
        }
        return switch (result.failure().code()) {
            case DOWNSTREAM_TIMEOUT, DOWNSTREAM_CONNECTION_FAILED, DOWNSTREAM_REQUEST_FAILED -> true;
            default -> false;
        };
    }
}
