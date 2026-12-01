package cn.pear.ai.gateway.application.access.command;

import cn.pear.ai.gateway.domain.support.model.valobj.EnableStatusEnum;

/**
 * 携带管理端提交的网关配置和用于并发校验的版本。
 *
 * @param version 调用方读取配置时取得的版本
 * @author LTWind
 * @date 2026/11/26
 */
public record UpdateGatewayCommand(
        String gatewayId,
        String gatewayName,
        String gatewayDesc,
        String serverVersion,
        EnableStatusEnum status,
        int version) {}
