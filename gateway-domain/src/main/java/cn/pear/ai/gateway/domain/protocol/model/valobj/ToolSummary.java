package cn.pear.ai.gateway.domain.protocol.model.valobj;

/**
 * 管理端工具标识、来源和可用状态。
 *
 * @author LTWind
 * @date 2026/11/21
 */
public record ToolSummary(
        long toolId,
        String toolName,
        String description,
        String sourceCode,
        int status,
        int presentInSource) {}
