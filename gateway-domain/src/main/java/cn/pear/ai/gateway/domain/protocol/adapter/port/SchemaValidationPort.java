package cn.pear.ai.gateway.domain.protocol.adapter.port;

import java.util.Map;

public interface SchemaValidationPort {
    void validateSchema(Map<String, Object> schema);

    void validateArguments(Map<String, Object> schema, Map<String, Object> arguments);
}
