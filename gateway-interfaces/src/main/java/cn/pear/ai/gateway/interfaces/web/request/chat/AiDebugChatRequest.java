package cn.pear.ai.gateway.interfaces.web.request.chat;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * 管理台提交的测试凭据和当前对话。
 *
 * @author LTWind
 * @date 2026/11/25
 */
public record AiDebugChatRequest(
        @NotBlank @Size(max = 256) @Pattern(regexp = "[A-Za-z0-9_-]+") String mcpApiKey,
        @NotEmpty @Size(max = 20) List<@NotNull @Valid AiDebugMessageRequest> messages) {}
