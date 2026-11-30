package cn.pear.ai.gateway.application.dto.chat;

/**
 * 调试面板可见的模型信息。
 *
 * @author LTWind
 * @date 2026/11/25
 */
public record AiDebugConfigDTO(String model, boolean ready) {}
