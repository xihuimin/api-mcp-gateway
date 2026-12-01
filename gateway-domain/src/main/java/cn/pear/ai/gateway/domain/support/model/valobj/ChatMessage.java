package cn.pear.ai.gateway.domain.support.model.valobj;

import java.util.List;

/**
 * 模型对话中的文字、工具调用或工具结果。
 *
 * @param role 消息的角色
 * @param text 文字正文
 * @param calls 模型在本条回复中提出的工具请求
 * @param toolCallId 工具结果对应的模型请求标识
 *
 * @author LTWind
 * @date 2026/11/25
 */
public record ChatMessage(String role, String text, List<OptionalToolCall> calls, String toolCallId) {
    public ChatMessage(String role, String text) {
        this(role, text, List.of(), null);
    }
}
