package cn.pear.ai.gateway.application.access.dto;

/**
 * 传递网关的展示信息、状态与配置版本。
 *
 * @author LTWind
 * @date 2026/11/21
 */
public record GatewayDTO(
        String gatewayId,
        String gatewayName,
        String gatewayDesc,
        String serverVersion,
        int status,
        int version) {}
