package cn.pear.ai.gateway.interfaces.web.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.List;

/**
 * 整体替换用户凭据的网关范围。
 *
 * @param gateways 授权的网关标识，空列表表示清空授权
 * @author LTWind
 * @date 2026/11/26
 */
public record UpdateApiKeyScopeRequest(@NotNull List<@NotBlank String> gateways) {}
