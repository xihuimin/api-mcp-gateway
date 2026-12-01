package cn.pear.ai.gateway.interfaces.web.request;

import static cn.pear.ai.gateway.domain.support.model.valobj.EnableStatusEnum.DISABLED_CODE;
import static cn.pear.ai.gateway.domain.support.model.valobj.EnableStatusEnum.ENABLED_CODE;
import static cn.pear.ai.gateway.interfaces.web.constant.AdminRequestConstants.GATEWAY_DESCRIPTION_MAX_LENGTH;
import static cn.pear.ai.gateway.interfaces.web.constant.AdminRequestConstants.GATEWAY_NAME_MAX_LENGTH;
import static cn.pear.ai.gateway.interfaces.web.constant.AdminRequestConstants.SERVER_VERSION_MAX_LENGTH;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * 创建网关所需的初始设置。
 *
 * @author LTWind
 * @date 2026/11/26
 */
public record CreateGatewayRequest(
        @NotBlank @Size(max = GATEWAY_NAME_MAX_LENGTH) String gatewayName,
        @Size(max = GATEWAY_DESCRIPTION_MAX_LENGTH) String gatewayDesc,
        @NotBlank @Size(max = SERVER_VERSION_MAX_LENGTH) String serverVersion,
        @NotNull @Min(DISABLED_CODE) @Max(ENABLED_CODE) Integer status) {}
