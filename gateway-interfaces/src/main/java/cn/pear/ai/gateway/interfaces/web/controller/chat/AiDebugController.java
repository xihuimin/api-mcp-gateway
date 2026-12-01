package cn.pear.ai.gateway.interfaces.web.controller.chat;

import cn.pear.ai.gateway.application.mcp.dto.AiDebugConfigDTO;
import cn.pear.ai.gateway.application.mcp.dto.AiDebugTurnDTO;
import cn.pear.ai.gateway.application.mcp.service.AiDebugAppService;
import cn.pear.ai.gateway.domain.support.exception.BizException;
import cn.pear.ai.gateway.domain.support.model.valobj.ChatMessage;
import cn.pear.ai.gateway.interfaces.web.filter.AdminSession;
import cn.pear.ai.gateway.interfaces.web.request.chat.AiDebugChatRequest;
import cn.pear.ai.gateway.interfaces.web.response.ApiResponse;

import jakarta.validation.Valid;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 提供网关所有者使用的 AI 工具调试接口。
 *
 * @author LTWind
 * @date 2026/11/25
 */
@RestController
@RequestMapping("/admin/gateways/{gateway}/ai-debug")
public class AiDebugController {
    private final AiDebugAppService aiDebugAppService;

    public AiDebugController(AiDebugAppService aiDebugAppService) {
        this.aiDebugAppService = aiDebugAppService;
    }

    /**
     * 返回当前网关调试所用模型的名称及就绪状态。
     *
     * @param userId 已登录的管理用户
     * @param gateway 目标网关标识
     * @return 页面可显示的模型配置摘要
     * @throws BizException 当前用户不拥有目标网关时抛出
     */
    @GetMapping
    public ApiResponse<AiDebugConfigDTO> config(@RequestAttribute(AdminSession.USER_ID_ATTRIBUTE) long userId,
            @PathVariable String gateway) {
        return ApiResponse.ok(aiDebugAppService.config(userId, gateway));
    }

    /**
     * 通过实际 MCP 端点执行一轮对话并返回调用记录。
     *
     * @param userId 已登录的管理用户
     * @param gateway 目标网关标识
     * @param request MCP Key 及待发送给模型的对话
     * @return 回复文字与工具调用明细
     * @throws BizException 当前用户不拥有目标网关、模型未配置或调试回合无法开始时抛出
     * @throws IllegalArgumentException 对话未以用户消息结尾时抛出
     */
    @PostMapping(consumes = "application/json")
    public ApiResponse<AiDebugTurnDTO> chat(@RequestAttribute(AdminSession.USER_ID_ATTRIBUTE) long userId,
            @PathVariable String gateway, @Valid @RequestBody AiDebugChatRequest request) {
        List<ChatMessage> history = request.messages().stream()
                .map(message -> new ChatMessage(message.role(), message.text()))
                .toList();
        return ApiResponse.ok(aiDebugAppService.chat(userId, gateway, request.mcpApiKey(), history));
    }
}
