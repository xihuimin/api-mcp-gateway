package cn.pear.ai.gateway.domain.protocol.model.valobj;

public record OperationPublication(
        ToolDefinition tool, RegisteredOperation existing, String newToolName) {}
