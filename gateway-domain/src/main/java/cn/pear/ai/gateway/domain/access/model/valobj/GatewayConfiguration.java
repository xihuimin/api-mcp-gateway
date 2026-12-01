package cn.pear.ai.gateway.domain.access.model.valobj;

/**
 * 网关的管理配置及乐观锁版本。
 *
 * @author LTWind
 * @date 2026/11/21
 */
public record GatewayConfiguration(
        String gatewayId,
        String gatewayName,
        String gatewayDesc,
        String serverVersion,
        int status,
        int version) {}
