package cn.pear.ai.gateway.application.dto.chat;

/**
 * MCP 工具调用的诊断信息。
 *
 * @param elapsedMs 此次 MCP 工具调用的耗时，单位毫秒
 * @author LTWind
 * @date 2026/11/25
 */
public record AiDebugTraceDTO(
        String tool,
        String arguments,
        String result,
        boolean isError,
        String errorCode,
        long elapsedMs) {}
