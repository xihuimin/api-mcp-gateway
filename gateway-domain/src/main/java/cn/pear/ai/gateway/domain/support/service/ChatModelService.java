package cn.pear.ai.gateway.domain.support.service;

import cn.pear.ai.gateway.domain.support.model.valobj.ChatMessage;
import cn.pear.ai.gateway.domain.support.model.valobj.ChatToolDefinition;

import java.util.List;

/**
 * 校验模型可用性并生成下一轮模型回复。
 *
 * @author LTWind
 * @date 2026/12/02
 */
public interface ChatModelService {
    /** 当前配置的模型名称。 */
    String model();

    /** 模型是否可供调试。 */
    boolean configured();

    /** 校验对话启动条件。 */
    void requireReady(List<ChatMessage> history);

    /** 生成一条回复及其请求的工具调用。 */
    ChatMessage complete(List<ChatMessage> messages, List<ChatToolDefinition> tools);
}
