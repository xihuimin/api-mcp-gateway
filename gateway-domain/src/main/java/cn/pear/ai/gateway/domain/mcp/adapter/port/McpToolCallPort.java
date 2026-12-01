package cn.pear.ai.gateway.domain.mcp.adapter.port;

import cn.pear.ai.gateway.domain.mcp.model.valobj.McpCallOutcome;
import cn.pear.ai.gateway.domain.mcp.model.valobj.McpClientIdentity;
import cn.pear.ai.gateway.domain.mcp.model.valobj.McpToolCall;

public interface McpToolCallPort {
    McpCallOutcome callTool(McpClientIdentity client, McpToolCall command, long startedAtNanos);

    void auditInvalidArguments(McpClientIdentity client, long startedAtNanos);
}
