package cn.pear.ai.gateway.interfaces.web.request;

import static cn.pear.ai.gateway.domain.support.constant.ToolCallQuotaConstants.MAX_RATE_LIMIT_PER_HOUR;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * 申请用户凭据及初始网关授权范围。
 *
 * @param rateLimitPerHour 小时额度，为空时使用部署默认值
 * @author LTWind
 * @date 2026/11/21
 */
public record CreateApiKeyRequest(
        @NotBlank @Size(max = 128) String name,
        Instant expireTime,
        @NotNull List<@NotBlank String> gateways,
        @Digits(integer = 10, fraction = 0) @Min(0) @Max(MAX_RATE_LIMIT_PER_HOUR) BigDecimal rateLimitPerHour) {}
