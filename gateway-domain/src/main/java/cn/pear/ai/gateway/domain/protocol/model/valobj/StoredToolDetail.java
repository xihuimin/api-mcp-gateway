package cn.pear.ai.gateway.domain.protocol.model.valobj;

/**
 * 同一次查询中的管理端工具定义和来源原文。
 *
 * @param sourceContent 发布来源保存的 OpenAPI 原文
 * @author LTWind
 * @date 2026/11/22
 */
public record StoredToolDetail(
        long toolId,
        String name,
        String description,
        java.util.Map<String, Object> inputSchema,
        String sourceCode,
        String sourceName,
        int status,
        int presentInSource,
        String method,
        String path,
        byte[] sourceContent) {}
