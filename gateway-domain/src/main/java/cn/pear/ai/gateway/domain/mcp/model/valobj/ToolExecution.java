package cn.pear.ai.gateway.domain.mcp.model.valobj;

import cn.pear.ai.gateway.domain.protocol.model.valobj.ToolRequestDefinition;

public record ToolExecution(
        long toolId, long sourceId, ToolRequestDefinition request) {
    @Override
    public String toString() {
        return "ToolExecution[toolId=" + toolId + ", sourceId=" + sourceId + "]";
    }
}
