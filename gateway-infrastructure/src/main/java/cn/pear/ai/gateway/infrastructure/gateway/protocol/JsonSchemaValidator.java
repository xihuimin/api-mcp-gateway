package cn.pear.ai.gateway.infrastructure.gateway.protocol;

import cn.pear.ai.gateway.domain.protocol.adapter.port.SchemaValidationPort;
import cn.pear.ai.gateway.domain.support.constant.BizErrorCodeEnum;
import cn.pear.ai.gateway.domain.support.exception.BizException;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.networknt.schema.JsonSchema;
import com.networknt.schema.JsonSchemaFactory;
import com.networknt.schema.SpecVersion;

import org.springframework.stereotype.Component;

import java.net.URI;
import java.util.Map;

/**
 * 以同一 JSON Schema 方言验证导入生成的定义和执行时的实参。
 *
 * @author LTWind
 * @date 2026/12/01
 */
@Component
public class JsonSchemaValidator implements SchemaValidationPort {
    private final JsonSchemaFactory schemas = JsonSchemaFactory.getInstance(SpecVersion.VersionFlag.V202012);
    private final JsonSchema metaSchema = schemas.getSchema(URI.create("classpath:draft/2020-12/schema"));
    private final ObjectMapper objectMapper;

    public JsonSchemaValidator(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public void validateDefinition(Map<String, Object> schema) {
        if (!metaSchema.validate(objectMapper.valueToTree(schema)).isEmpty()) {
            throw new BizException(BizErrorCodeEnum.INVALID_SPECIFICATION, "Invalid JSON Schema in operation");
        }
    }

    void validateArguments(JsonNode schema, JsonNode arguments) {
        if (!schemas.getSchema(schema).validate(arguments).isEmpty()) {
            throw new IllegalArgumentException("Arguments do not match the published input schema");
        }
    }
}
