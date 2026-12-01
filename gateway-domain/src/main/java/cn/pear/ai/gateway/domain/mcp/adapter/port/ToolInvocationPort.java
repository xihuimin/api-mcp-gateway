package cn.pear.ai.gateway.domain.mcp.adapter.port;

import cn.pear.ai.gateway.domain.mcp.model.valobj.ToolExecution;
import cn.pear.ai.gateway.domain.support.model.valobj.DownstreamResult;

import java.util.Map;

public interface ToolInvocationPort {
    DownstreamResult invoke(ToolExecution execution, Map<String, Object> arguments);
}
