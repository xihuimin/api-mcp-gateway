package cn.pear.ai.gateway.domain.mcp.model.valobj;

/**
 * 通过鉴权的本次请求身份及目标网关信息。
 *
 * @param rateLimitPerHour 凭据每小时调用上限，空值使用部署默认额度
 * @author LTWind
 * @date 2026/11/21
 */
public record McpClientIdentity(
        long userId,
        long keyId,
        String gateway,
        String name,
        String description,
        String version,
        Long rateLimitPerHour) {}
