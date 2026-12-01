package cn.pear.ai.gateway.application.protocol.dto;

import java.util.List;
import java.util.Map;

/**
 * 管理端用于比对来源操作与已发布 MCP 输入定义的工具详情。
 *
 * @param toolId 工具标识的十进制字符串，避免浏览器解析大整数时丢失精度
 * @param presentInSource 来源的当前规范中是否仍有该操作，取值为 0 或 1
 * @param inputSchema 已发布工具使用的输入 Schema
 * @param originalOperation 当前规范中的原始操作，找不到时为空
 * @param pathParameters 当前规范中定义在路径层级的参数
 * @author LTWind
 * @date 2026/11/23
 */
public record ToolDetailDTO(
        String toolId,
        String name,
        String description,
        String source,
        String sourceName,
        int status,
        int presentInSource,
        String method,
        String path,
        Map<String, Object> inputSchema,
        Map<String, Object> originalOperation,
        List<Map<String, Object>> pathParameters) {}
