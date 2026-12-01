package cn.pear.ai.gateway.domain.protocol.model.aggregate;

import cn.pear.ai.gateway.domain.protocol.model.valobj.ToolDefinition;

import java.util.List;

/**
 * 同次解析的格式版本、工具定义与基础地址回退配置。
 *
 * @author LTWind
 * @date 2026/11/21
 */
public record OpenApiPublication(
        String formatVersion,
        List<ToolDefinition> tools,
        String fallbackBaseUrl) {
    public OpenApiPublication {
        tools = List.copyOf(tools);
    }
}
