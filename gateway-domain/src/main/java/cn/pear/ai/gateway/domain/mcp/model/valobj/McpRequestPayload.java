package cn.pear.ai.gateway.domain.mcp.model.valobj;

import java.util.Collections;
import java.util.List;
import java.util.Map;

public record McpRequestPayload(Object json) {
    public static McpRequestPayload fromJson(Object value) {
        return new McpRequestPayload(value);
    }

    public List<?> messages() {
        return json instanceof List<?> batch ? batch : Collections.singletonList(json);
    }

    public boolean standaloneInitialize() {
        return json instanceof Map<?, ?> object && "initialize".equals(object.get("method"));
    }
}
