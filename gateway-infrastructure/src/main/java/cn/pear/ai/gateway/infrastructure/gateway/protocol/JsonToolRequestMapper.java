package cn.pear.ai.gateway.infrastructure.gateway.protocol;

import cn.pear.ai.gateway.domain.protocol.adapter.port.ToolRequestMapper;
import cn.pear.ai.gateway.domain.protocol.exception.InvalidToolArgumentsException;
import cn.pear.ai.gateway.domain.protocol.model.valobj.BindingSerialization;
import cn.pear.ai.gateway.domain.protocol.model.valobj.ToolBinding;
import cn.pear.ai.gateway.domain.protocol.model.valobj.ToolBindingLocationEnum;
import cn.pear.ai.gateway.domain.protocol.model.valobj.ToolRequestDefinition;
import cn.pear.ai.gateway.domain.support.model.valobj.BoundHttpRequest;

import com.fasterxml.jackson.core.JsonPointer;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.StringJoiner;
import java.util.function.Function;
import java.util.regex.Pattern;

/**
 * 使用发布时保存的 JSON Schema 和绑定生成 HTTP 请求，映射下游可公开的字段错误。
 *
 * @author LTWind
 * @date 2026/12/01
 */
@Component
public class JsonToolRequestMapper implements ToolRequestMapper {
    private static final Pattern VALIDATION_POINTER = Pattern.compile("#(?:/[A-Za-z0-9_-]{1,64}){1,8}");
    private final JsonSchemaValidator jsonSchemaValidator;
    private final ObjectMapper objectMapper;

    public JsonToolRequestMapper(ObjectMapper objectMapper, JsonSchemaValidator jsonSchemaValidator) {
        this.jsonSchemaValidator = jsonSchemaValidator;
        this.objectMapper = objectMapper;
    }

    @Override
    public BoundHttpRequest bind(ToolRequestDefinition tool, Map<String, Object> arguments) {
        JsonNode args = objectMapper.valueToTree(arguments);
        JsonNode schema = objectMapper.valueToTree(tool.inputSchema());
        jsonSchemaValidator.validateArguments(schema, args);
        return bind(tool, args, schema);
    }

    private List<String> invalidFields(JsonNode schema, String bodyPath, byte[] responseBody) {
        JsonNode bodySchema = schema;
        for (JsonPointer pointer = JsonPointer.compile(bodyPath); !pointer.matches(); pointer = pointer.tail()) {
            bodySchema = bodySchema.path("properties").path(pointer.getMatchingProperty());
        }
        JsonNode problem;
        try {
            problem = objectMapper.readTree(responseBody);
        } catch (IOException ignored) {
            return List.of();
        }
        if (problem == null || !problem.path("errors").isArray()) {
            return List.of();
        }
        Set<String> fields = new LinkedHashSet<>();
        for (JsonNode error : problem.path("errors")) {
            String pointer = error.path("pointer").textValue();
            if (pointer == null || !VALIDATION_POINTER.matcher(pointer).matches()) {
                continue;
            }
            JsonNode fieldSchema = bodySchema;
            for (String segment : pointer.substring(2).split("/")) {
                fieldSchema = fieldSchema.path("properties").path(segment);
            }
            // 只输出已发布 Schema 中的字段路径，忽略下游提供的 detail 和其他自由文本。
            if (fieldSchema.isObject()) {
                fields.add(bodyPath + pointer.substring(1));
                if (fields.size() == 10) {
                    break;
                }
            }
        }
        return List.copyOf(fields);
    }

    private BoundHttpRequest bind(ToolRequestDefinition tool, JsonNode args, JsonNode schema) {
        String path = tool.path();
        StringJoiner query = new StringJoiner("&");
        StringJoiner cookies = new StringJoiner("; ");
        List<Map.Entry<String, String>> headers = new ArrayList<>();
        JsonNode body = null;
        if (tool.callOptions().get("headers") instanceof Map<?, ?> fixed) {
            fixed.forEach((name, value) -> headers.add(Map.entry(name.toString(), value.toString())));
        }
        // argumentPath 是 MCP 入参的 JSON Pointer。比如 /query_id 从 args 中取出 query_id 的值。
        // location 决定写到 HTTP 的哪个位置，destination 是下游参数名，例如查询参数 id。
        for (ToolBinding binding : tool.bindings()) {
            JsonNode value = args.at(binding.argumentPath());
            // 必填项已经过 Schema 校验，这里跳过未传入的可选项。
            if (value.isMissingNode()) {
                continue;
            }
            String name = binding.destination();
            switch (binding.location()) {
                case PATH -> {
                    String segment = value.asText();
                    if (segment.equals(".") || segment.equals("..") || segment.isEmpty()) {
                        throw new InvalidToolArgumentsException("arguments" + binding.argumentPath()
                                + ": supply a non-empty path segment other than . or ..");
                    }
                    // 将值里的斜杠按数据编码，使实参始终占用一个路径段。
                    path = path.replace("{" + name + "}", encode(segment).replace("+", "%20"));
                }
                case QUERY -> addQueryParameter(query, binding, value);
                case HEADER -> headers.add(Map.entry(name, value.asText()));
                case COOKIE -> cookies.add(name + "=" + encode(value.asText()));
                case BODY -> {
                    // 空 destination 表示此值就是整段 JSON 请求体。
                    if (!name.isEmpty()) {
                        throw new IllegalStateException("Unsupported stored body binding");
                    }
                    body = value;
                }
            }
        }
        if (cookies.length() > 0) {
            headers.add(Map.entry("Cookie", cookies.toString()));
        }
        if (body != null) {
            headers.add(Map.entry("Content-Type", "application/json"));
        }
        Optional<ToolBinding> bodyBinding = tool.bindings().stream()
                .filter(binding -> binding.location() == ToolBindingLocationEnum.BODY)
                .findFirst();
        Function<byte[], List<String>> fields = bodyBinding
                .<Function<byte[], List<String>>>map(binding -> bytes -> invalidFields(schema, binding.argumentPath(), bytes))
                .orElse(null);
        URI uri = URI.create(tool.baseUrl() + path + (query.length() == 0 ? "" : "?" + query));
        return new BoundHttpRequest(tool.method(), uri, headers, body == null ? null : body.toString(), fields);
    }

    private void addQueryParameter(StringJoiner query, ToolBinding binding, JsonNode value) {
        // 标量直接生成一个键值对，空数组直接跳过。
        if (!value.isArray()) {
            query.add(encode(binding.destination()) + "=" + encode(value.asText()));
            return;
        }
        if (value.isEmpty()) {
            return;
        }
        // style 和 explode 由导入阶段写入绑定。缺省按 form 和 explode=true 处理。
        BindingSerialization serialization = Objects.requireNonNullElse(binding.serialization(), BindingSerialization.DEFAULT);
        String prefix = encodeQueryArrayComponent(binding.destination()) + "=";
        String style = Objects.requireNonNullElse(serialization.style(), "form");
        if ("form".equals(style) && !Boolean.FALSE.equals(serialization.explode())) {
            // 每个元素各生成一个同名键值对，例如 status=paid&status=delivered。
            for (JsonNode item : value) {
                query.add(prefix + encodeQueryArrayComponent(item.asText()));
            }
            return;
        }

        // 分隔形式只生成一个键值对。比如 form 且 explode=false 时得到 status=paid,delivered。
        String delimiter = switch (style) {
            case "form" -> ",";
            case "spaceDelimited" -> "%20";
            case "pipeDelimited" -> "%7C";
            default -> throw new IllegalStateException("Unsupported stored query array style");
        };
        StringJoiner items = new StringJoiner(delimiter);
        for (JsonNode item : value) {
            // 先编码元素，再用分隔符拼接。元素里的逗号会写成 %2C，与分隔用的逗号区分。
            String encoded = encodeQueryArrayComponent(item.asText());
            // 空格与竖线作为分隔符时也要编码，编码后无法区分它们在元素内的用法。
            if (encoded.contains(delimiter)) {
                throw new InvalidToolArgumentsException("arguments" + binding.argumentPath()
                        + ": remove the separator from the array item");
            }
            items.add(encoded);
        }
        query.add(prefix + items);
    }

    private static String encodeQueryArrayComponent(String value) {
        return encode(value).replace("+", "%20").replace("*", "%2A").replace("%7E", "~");
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}
