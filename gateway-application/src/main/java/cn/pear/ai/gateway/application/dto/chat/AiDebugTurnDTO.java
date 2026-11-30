package cn.pear.ai.gateway.application.dto.chat;

import java.util.List;

/**
 * 单次对话的模型文本、调用明细和可选失败说明。
 *
 * @author LTWind
 * @date 2026/11/25
 */
public record AiDebugTurnDTO(String reply, List<AiDebugTraceDTO> calls, String error) {}
