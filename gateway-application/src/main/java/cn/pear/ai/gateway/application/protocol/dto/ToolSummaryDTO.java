package cn.pear.ai.gateway.application.protocol.dto;

/**
 * 管理端工具标识、来源和可用状态。
 *
 * @param presentInSource 来源的当前规范中是否仍有该操作，取值为 0 或 1
 * @author LTWind
 * @date 2026/11/21
 */
public record ToolSummaryDTO(
        long toolId,
        String name,
        String description,
        String source,
        int status,
        int presentInSource) {}
