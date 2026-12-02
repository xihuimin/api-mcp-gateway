package cn.pear.ai.gateway.application.mcp.dto;

import java.util.List;

/**
 * 单次对话的模型文本、调用明细和可选失败说明。
 *
 * @author LTWind
 * @date 2026/11/25
 */
public record ChatTurnDTO(String reply, List<ChatTraceDTO> calls, String error) {}
