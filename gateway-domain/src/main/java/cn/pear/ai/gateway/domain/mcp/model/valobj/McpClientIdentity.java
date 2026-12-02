package cn.pear.ai.gateway.domain.mcp.model.valobj;

/**
 * 通过鉴权的本次请求身份及目标网关信息。
 *
 * @param userId 凭据所有者主键
 * @param keyId 已通过鉴权的凭据主键
 * @param gateway 本次请求的网关标识
 * @param name 握手时公告的服务名称
 * @param description 可选的服务说明
 * @param version 服务端配置的版本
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
