package cn.pear.ai.gateway.application.mcp.service;

import cn.pear.ai.gateway.application.mcp.dto.ChatConfigDTO;
import cn.pear.ai.gateway.application.mcp.dto.ChatTurnDTO;
import cn.pear.ai.gateway.domain.support.model.valobj.ChatMessage;

import java.util.List;

/**
 * 通过真实 MCP 会话调试当前网关工具的用例入口。
 *
 * @author LTWind
 * @date 2026/12/01
 */
public interface ChatAppService {
    /**
     * 返回当前网关的模型就绪情况。
     *
     * @param userId 已登录的管理用户
     * @param gateway 目标网关标识
     * @return 模型名和就绪状态
     */
    ChatConfigDTO config(long userId, String gateway);

    /**
     * 在实际 MCP 会话中运行一轮模型对话。
     *
     * @param userId 已登录的管理用户
     * @param gateway 目标网关标识
     * @param apiKey 客户端用于调用当前网关的完整 MCP Key
     * @param history 用户和助手此前的对话，最后一条为当前用户问题
     * @return 模型回复和本回合的调用明细
     */
    ChatTurnDTO chat(long userId, String gateway, String apiKey, List<ChatMessage> history);
}
