package cn.pear.ai.gateway.infrastructure.dao.projection.protocol;

/**
 * 关联来源及操作状态的管理视图。
 *
 * @author LTWind
 * @date 2026/11/21
 */
public record ToolSummaryRow(
        long toolId,
        String toolName,
        String toolDescription,
        String sourceCode,
        int status,
        int presentInSource) {}
