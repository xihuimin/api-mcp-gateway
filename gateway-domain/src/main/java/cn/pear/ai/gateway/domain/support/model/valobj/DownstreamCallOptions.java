package cn.pear.ai.gateway.domain.support.model.valobj;

import java.util.Map;
import java.util.Set;

/**
 * 将已有部署默认值和操作覆盖值解析为一次调用的有效策略。
 *
 * @param timeoutMs 单次请求的超时，包含读取响应体
 * @param retryCount 首次请求失败后额外允许的尝试次数
 * @param retryBackoffMs 第一次重试前的等待时间
 * @author LTWind
 * @date 2026/11/26
 */
public record DownstreamCallOptions(int timeoutMs, int retryCount, int retryBackoffMs) {
    public static final String TIMEOUT_MS = "timeoutMs";
    public static final String RETRY_COUNT = "retryCount";
    public static final String RETRY_BACKOFF_MS = "retryBackoffMs";
    public static final Set<String> OVERRIDE_NAMES = Set.of(TIMEOUT_MS, RETRY_COUNT, RETRY_BACKOFF_MS);
    private static final int MAX_RETRY_COUNT = 3;

    public DownstreamCallOptions {
        if (!isValidOverride(TIMEOUT_MS, timeoutMs) || !isValidOverride(RETRY_COUNT, retryCount)
                || !isValidOverride(RETRY_BACKOFF_MS, retryBackoffMs)) {
            throw new IllegalArgumentException("Invalid downstream call defaults");
        }
    }

    public static boolean isValidOverride(String name, int value) {
        return switch (name) {
            case TIMEOUT_MS -> value > 0;
            case RETRY_COUNT -> value >= 0 && value <= MAX_RETRY_COUNT;
            case RETRY_BACKOFF_MS -> value >= 0;
            default -> false;
        };
    }

    public static boolean isRetryableMethod(String method) {
        return "GET".equals(method) || "HEAD".equals(method);
    }

    public DownstreamCallOptions forOperation(String method, Map<String, Object> overrides) {
        int retries = isRetryableMethod(method) ? option(overrides, RETRY_COUNT, retryCount, 0, MAX_RETRY_COUNT) : 0;
        return new DownstreamCallOptions(
                option(overrides, TIMEOUT_MS, timeoutMs, 1, Integer.MAX_VALUE),
                retries,
                option(overrides, RETRY_BACKOFF_MS, retryBackoffMs, 0, Integer.MAX_VALUE));
    }

    private static int option(Map<String, Object> overrides, String name, int fallback, int min, int max) {
        Object value = overrides.get(name);
        // 存量 JSON 配置可能未校验，继续沿用边界修正和默认回退。
        return value instanceof Number number ? (int) Math.max(min, Math.min(max, number.longValue())) : fallback;
    }
}
