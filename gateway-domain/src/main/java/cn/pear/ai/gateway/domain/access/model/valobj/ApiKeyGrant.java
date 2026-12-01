package cn.pear.ai.gateway.domain.access.model.valobj;

/**
 * 逐请求鉴权结果；凭据有效但未获网关授权时网关名称为空。
 *
 * @param rateLimitPerHour 凭据每小时调用上限，空值使用部署默认额度
 * @author LTWind
 * @date 2026/11/21
 */
public record ApiKeyGrant(
        long userId,
        long keyId,
        String gatewayName,
        String gatewayDesc,
        String serverVersion,
        Long rateLimitPerHour) {}
