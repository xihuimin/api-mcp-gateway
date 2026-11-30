package cn.pear.ai.gateway.domain.model.tool;

import java.util.List;
import java.util.Map;

/**
 * 一次发布的操作、工具描述及请求映射。
 *
 * @author LTWind
 * @date 2026/11/20
 */
public record Tool(
        String name,
        String description,
        String method,
        String path,
        String baseUrl,
        Map<String, Object> inputSchema,
        List<String> tags,
        List<ToolBinding> bindings,
        Map<String, Object> callOptions) {}
