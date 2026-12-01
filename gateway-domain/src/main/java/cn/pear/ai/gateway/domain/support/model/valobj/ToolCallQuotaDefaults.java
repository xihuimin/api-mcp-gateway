package cn.pear.ai.gateway.domain.support.model.valobj;

import static cn.pear.ai.gateway.domain.support.constant.ToolCallQuotaConstants.MAX_RATE_LIMIT_PER_HOUR;

/**
 * 当前部署对未单独配置额度的 API Key 使用的小时上限。
 *
 * @author LTWind
 * @date 2026/11/25
 */
public record ToolCallQuotaDefaults(long keyPerHour) {
    public ToolCallQuotaDefaults {
        if (keyPerHour < 0 || keyPerHour > MAX_RATE_LIMIT_PER_HOUR) {
            throw new IllegalArgumentException("Default API Key rate limit must be within the supported range");
        }
    }

    /** 返回适用于指定 Key 的小时额度。 */
    public long limitFor(Long keyLimitPerHour) {
        return keyLimitPerHour == null ? keyPerHour : keyLimitPerHour;
    }
}
