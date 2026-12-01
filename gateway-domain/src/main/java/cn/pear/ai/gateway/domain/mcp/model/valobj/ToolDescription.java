package cn.pear.ai.gateway.domain.mcp.model.valobj;

import java.util.Map;

/**
 * 直接取自已发布工具的客户端可见描述。
 *
 * @author LTWind
 * @date 2026/11/21
 */
public record ToolDescription(String name, String description, Map<String, Object> inputSchema) {}
