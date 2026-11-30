package cn.pear.ai.gateway.infrastructure.persistence.projection;

/** 管理端工具详情与当前来源原文。 */
public record ToolDetailRow(
        long toolId,
        String toolName,
        String toolDescription,
        String sourceCode,
        String sourceName,
        int status,
        int presentInSource,
        String method,
        String path,
        String inputSchema,
        byte[] sourceContent) {}
