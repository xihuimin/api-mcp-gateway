package cn.pear.ai.gateway.domain.support.model.valobj;

public record ChatToolDefinition(
        String name, String description, java.util.Map<String, Object> inputSchema) {}
