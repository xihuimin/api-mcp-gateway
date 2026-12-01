package cn.pear.ai.gateway.infrastructure.gateway.protocol;

import cn.pear.ai.gateway.domain.protocol.adapter.port.SchemaValidationPort;
import cn.pear.ai.gateway.domain.support.constant.BizErrorCodeEnum;
import cn.pear.ai.gateway.domain.support.exception.BizException;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.networknt.schema.JsonSchemaFactory;
import com.networknt.schema.SpecVersion;

import org.springframework.stereotype.Component;

import java.net.URI;
import java.util.Map;

@Component
public class JsonSchemaValidator implements SchemaValidationPort {
    private final JsonSchemaFactory factory =
            JsonSchemaFactory.getInstance(SpecVersion.VersionFlag.V202012);
    private final ObjectMapper json;

    public JsonSchemaValidator(ObjectMapper json) {
        this.json = json;
    }

    public void validateSchema(Map<String, Object> schema) {
        if (!factory.getSchema(URI.create("classpath:draft/2020-12/schema"))
                .validate(json.valueToTree(schema))
                .isEmpty()) {
            throw new BizException(
                    BizErrorCodeEnum.INVALID_SPECIFICATION, "Invalid JSON Schema in operation");
        }
    }

    public void validateArguments(Map<String, Object> schema, Map<String, Object> arguments) {
        JsonNode node = json.valueToTree(schema);
        if (!factory.getSchema(node).validate(json.valueToTree(arguments)).isEmpty()) {
            throw new IllegalArgumentException("Arguments do not match the published input schema");
        }
    }
}
