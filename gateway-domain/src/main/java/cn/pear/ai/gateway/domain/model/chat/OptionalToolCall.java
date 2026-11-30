package cn.pear.ai.gateway.domain.model.chat;

/**
 * 模型选择的工具及其生成的参数。
 *
 * @author LTWind
 * @date 2026/11/25
 */
public record OptionalToolCall(String id, String name, String arguments) {}
