package cn.pear.ai.gateway.domain.protocol.adapter.port;

import cn.pear.ai.gateway.domain.protocol.model.valobj.ToolRequestDefinition;
import cn.pear.ai.gateway.domain.support.model.valobj.BoundHttpRequest;

import java.util.Map;

public interface ToolRequestMapper {
    void validate(ToolRequestDefinition tool, Map<String, Object> arguments);

    BoundHttpRequest bind(
            ToolRequestDefinition tool, Map<String, Object> arguments);
}
