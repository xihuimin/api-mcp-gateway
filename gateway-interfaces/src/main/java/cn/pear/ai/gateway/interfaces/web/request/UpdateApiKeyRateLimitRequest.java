package cn.pear.ai.gateway.interfaces.web.request;

import static cn.pear.ai.gateway.domain.support.constant.ToolCallQuotaConstants.MAX_RATE_LIMIT_PER_HOUR;

import com.fasterxml.jackson.annotation.JsonProperty;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

import java.math.BigDecimal;

/**
 * 修改小时额度，显式传入 null 表示恢复部署默认值。
 *
 * @author LTWind
 * @date 2026/11/25
 */
public record UpdateApiKeyRateLimitRequest(
        @JsonProperty(required = true)
        @Digits(integer = 10, fraction = 0) @Min(0) @Max(MAX_RATE_LIMIT_PER_HOUR) BigDecimal rateLimitPerHour) {}
