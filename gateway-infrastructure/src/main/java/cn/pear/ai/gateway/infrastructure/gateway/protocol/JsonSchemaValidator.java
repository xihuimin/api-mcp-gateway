package cn.pear.ai.gateway.infrastructure.gateway.protocol;

import cn.pear.ai.gateway.domain.protocol.adapter.port.SchemaValidationPort;
import cn.pear.ai.gateway.domain.protocol.exception.InvalidToolArgumentsException;
import cn.pear.ai.gateway.domain.support.constant.BizErrorCodeEnum;
import cn.pear.ai.gateway.domain.support.exception.BizException;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.networknt.schema.JsonSchema;
import com.networknt.schema.JsonSchemaFactory;
import com.networknt.schema.SpecVersion;
import com.networknt.schema.ValidationMessage;

import org.springframework.stereotype.Component;

import java.net.URI;
import java.util.Map;
import java.util.Set;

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
        Set<ValidationMessage> errors = schemas.getSchema(schema).validate(arguments);
        if (errors.isEmpty()) {
            return;
        }
        // 校验库的原始消息可能包含实参值；只导出实例路径及已发布的约束。
        ValidationMessage error = errors.iterator().next();
        String path = "arguments" + error.getInstanceLocation().toString().replaceFirst("^\\$", "");
        String hint = switch (error.getType()) {
            case "required" -> "supply this required field";
            case "type" -> "use the published type " + error.getSchemaNode();
            case "additionalProperties" -> "remove the undeclared field";
            default -> "match the " + error.getType() + " constraint in the endpoint input schema";
        };
        if (error.getProperty() != null && ("required".equals(error.getType())
                || "additionalProperties".equals(error.getType()))) {
            path += "." + error.getProperty();
        }
        throw new InvalidToolArgumentsException(path + ": " + hint);
    }
}
