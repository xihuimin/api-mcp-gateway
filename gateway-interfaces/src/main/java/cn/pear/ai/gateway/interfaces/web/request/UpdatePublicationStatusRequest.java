package cn.pear.ai.gateway.interfaces.web.request;

import static cn.pear.ai.gateway.domain.support.model.valobj.EnableStatusEnum.DISABLED_CODE;
import static cn.pear.ai.gateway.domain.support.model.valobj.EnableStatusEnum.ENABLED_CODE;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/**
 * 设置来源或工具的启用状态。
 *
 * @param status 0 表示禁用，1 表示启用
 * @author LTWind
 * @date 2026/11/21
 */
public record UpdatePublicationStatusRequest(@NotNull @Min(DISABLED_CODE) @Max(ENABLED_CODE) Integer status) {}
