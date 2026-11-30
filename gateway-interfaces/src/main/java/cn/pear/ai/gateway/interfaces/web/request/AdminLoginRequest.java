package cn.pear.ai.gateway.interfaces.web.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 管理端登录请求。
 *
 * @author LTWind
 * @date 2026/11/21
 */
public record AdminLoginRequest(
        @NotBlank @Size(max = 64) String username,
        @NotBlank @Size(max = 1024) String password) {}
