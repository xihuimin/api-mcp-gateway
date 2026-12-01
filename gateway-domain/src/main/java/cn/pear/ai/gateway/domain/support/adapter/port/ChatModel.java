package cn.pear.ai.gateway.domain.support.adapter.port;

import cn.pear.ai.gateway.domain.support.model.valobj.ChatMessage;
import cn.pear.ai.gateway.domain.support.model.valobj.ChatToolDefinition;

import java.util.List;

/**
 * 调用服务器配置的模型并接收文本和工具调用请求。
 *
 * @author LTWind
 * @date 2026/11/25
 */
public interface ChatModel {
    /**
     * 检查服务端是否已配置模型名和模型 API Key。
     *
     * @return 是否可以发起模型调用
     */
    boolean configured();

    /**
     * 获取当前配置的模型名。
     *
     * @return 用于显示和调用的模型标识
     */
    String model();

    /**
     * 请求模型基于对话和可用工具生成下一条消息。
     *
     * @param messages 已完成的对话消息和工具结果
     * @param tools 当前 MCP 会话允许模型调用的工具
     * @return 模型返回的回复和工具请求
     */
    ChatMessage complete(List<ChatMessage> messages, List<ChatToolDefinition> tools);
}
