package cn.pear.ai.gateway.interfaces.web.request.chat;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * 接收页面输入的用户文字和已有的助手回复。
 *
 * @author LTWind
 * @date 2026/11/25
 */
public record AiDebugMessageRequest(
        @NotBlank @Pattern(regexp = "user|assistant") String role,
        @NotBlank @Size(max = 4000) String text) {}
