package cn.pear.ai.gateway.domain.mcp.model.valobj;

import java.util.Map;

/**
 * MCP 工具发现返回的描述及输入定义。
 *
 * @author LTWind
 * @date 2026/11/25
 */
public record McpTool(String name, String description, Map<String, Object> inputSchema) {}
