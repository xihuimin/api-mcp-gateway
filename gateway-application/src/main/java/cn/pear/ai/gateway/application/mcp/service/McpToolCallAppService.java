package cn.pear.ai.gateway.application.mcp.service;

import cn.pear.ai.gateway.domain.mcp.adapter.port.McpToolCallPort;
import cn.pear.ai.gateway.domain.mcp.model.valobj.McpClientIdentity;
import cn.pear.ai.gateway.domain.support.exception.BizException;

public interface McpToolCallAppService extends McpToolCallPort {
    void auditRejectedCall(String gateway, BizException failure, long startedAtNanos);

    void auditBlockedCall(McpClientIdentity client, String reason, long startedAtNanos);
}
