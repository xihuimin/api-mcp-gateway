package cn.pear.ai.gateway.domain.protocol.model.valobj;

import java.util.List;

public record ToolDefinition(
        String name, String description, ToolRequestDefinition request, List<String> tags) {
    public ToolDefinition {
        tags = List.copyOf(tags);
    }
}
