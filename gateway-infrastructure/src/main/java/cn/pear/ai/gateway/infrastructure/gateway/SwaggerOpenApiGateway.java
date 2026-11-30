package cn.pear.ai.gateway.infrastructure.gateway;

import static cn.pear.ai.gateway.domain.constant.BizErrorCodeEnum.INVALID_SPECIFICATION;

import cn.pear.ai.gateway.domain.exception.BizException;
import cn.pear.ai.gateway.domain.gateway.OpenApiGateway;
import cn.pear.ai.gateway.domain.model.source.OpenApiOriginalOperation;
import cn.pear.ai.gateway.domain.model.source.OpenApiPublication;
import cn.pear.ai.gateway.domain.model.tool.DownstreamCallOptions;
import cn.pear.ai.gateway.domain.model.tool.Tool;
import cn.pear.ai.gateway.domain.model.tool.ToolBinding;
import cn.pear.ai.gateway.domain.model.tool.ToolBindingLocationEnum;
import cn.pear.ai.gateway.domain.model.tool.ToolNameAllocator;
import cn.pear.ai.gateway.infrastructure.config.DownstreamProperties;
import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;

import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.URI;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * 将 OpenAPI 的 HTTP 操作转换为 MCP 工具。
 * 输入 Schema 描述 MCP 客户端可传的参数，绑定记录说明这些参数如何还原为下游 HTTP 请求。
 *
 * @author LTWind
 * @date 2026/11/20
 */
@Component
public class SwaggerOpenApiGateway implements OpenApiGateway {
    private static final ObjectMapper YAML =
            new ObjectMapper(new YAMLFactory())
                    .enable(JsonParser.Feature.STRICT_DUPLICATE_DETECTION);
    private static final Set<String> METHODS =
            Set.of("get", "head", "post", "put", "patch", "delete", "options");
    private static final Set<String> SCALAR_TYPES = Set.of("string", "number", "boolean", "integer");
    private static final Pattern VARIABLE = Pattern.compile("\\{([^{}]+)}");
    private static final String CALL_OPTIONS_EXTENSION = "x-mcp-call-options";
    private static final Set<String> SCHEMA_KEYS =
            Set.of(
                    "type",
                    "properties",
                    "items",
                    "additionalProperties",
                    "required",
                    "enum",
                    "const",
                    "title",
                    "description",
                    "default",
                    "examples",
                    "example",
                    "format",
                    "minimum",
                    "maximum",
                    "exclusiveMinimum",
                    "exclusiveMaximum",
                    "multipleOf",
                    "pattern",
                    "minLength",
                    "maxLength",
                    "minItems",
                    "maxItems",
                    "uniqueItems",
                    "minProperties",
                    "maxProperties",
                    "nullable",
                    "readOnly",
                    "writeOnly",
                    "deprecated");
    private static final com.networknt.schema.JsonSchema META_SCHEMA =
            com.networknt.schema.JsonSchemaFactory.getInstance(
                            com.networknt.schema.SpecVersion.VersionFlag.V202012)
                    .getSchema(URI.create("classpath:draft/2020-12/schema"));
    private final DownstreamProperties downstreamProperties;

    public SwaggerOpenApiGateway(DownstreamProperties downstreamProperties) {
        this.downstreamProperties = downstreamProperties;
    }

    @Override
    public OpenApiPublication parse(byte[] specification, String baseUrl) {
        try {
            // 直接读取原始 JSON/YAML，保留嵌套约束并在读取时检测重复字段。
            JsonNode doc = YAML.readTree(specification);
            require(
                    doc != null
                            && doc.path("openapi").asText().matches("3\\.[01]\\.\\d+")
                            && doc.path("paths").isObject(),
                    "Expected OpenAPI 3.0 or 3.1 with paths");
            List<Tool> tools = new ArrayList<>();
            var paths = doc.path("paths").fields();
            while (paths.hasNext()) {
                var path = paths.next();
                if (path.getKey().startsWith("x-")) {
                    continue;
                }
                JsonNode item = resolve(doc, path.getValue(), new HashSet<>());
                require(item.isObject() && path.getKey().startsWith("/"), "Invalid path item");
                // 路径节点还可以包含共享参数和服务器配置，只有支持的 HTTP 操作才会生成工具。
                var operations = item.fields();
                while (operations.hasNext()) {
                    var entry = operations.next();
                    if (METHODS.contains(entry.getKey())) {
                        tools.add(
                                operation(
                                        doc,
                                        item,
                                        entry.getValue(),
                                        path.getKey(),
                                        entry.getKey(),
                                        baseUrl));
                    }
                }
            }
            // Swagger 用于检查文档的基本元数据，工具定义和引用解析均以上面的原始节点为准。
            var options = new io.swagger.v3.parser.core.models.ParseOptions();
            options.setResolve(false);
            options.setValidateExternalRefs(false);
            var parsed =
                    new io.swagger.v3.parser.util.OpenAPIDeserializer()
                            .deserialize(doc, null, options);
            require(
                    parsed.getOpenAPI() != null && parsed.getOpenAPI().getInfo() != null,
                    "Invalid OpenAPI document metadata");
            return new OpenApiPublication(
                    parsed.getOpenAPI().getOpenapi(),
                    List.copyOf(tools),
                    baseUrl == null ? Objects.toString(downstreamProperties.baseUrl(), null) : null);
        } catch (IOException | IllegalArgumentException e) {
            throw new BizException(INVALID_SPECIFICATION, e);
        }
    }

    @Override
    public Optional<OpenApiOriginalOperation> originalOperation(
            byte[] specification, String method, String path) {
        try {
            JsonNode doc = YAML.readTree(specification);
            JsonNode item = resolve(doc, doc.path("paths").path(path), new HashSet<>());
            JsonNode operation = item.path(method.toLowerCase(Locale.ROOT));
            if (!operation.isObject()) {
                return Optional.empty();
            }
            // 管理台展示原始定义时，分别保留路径级共享参数和操作级声明。
            JsonNode parameters = item.path("parameters");
            return Optional.of(
                    new OpenApiOriginalOperation(
                            YAML.convertValue(operation, new TypeReference<>() {}),
                            parameters.isArray()
                                    ? YAML.convertValue(parameters, new TypeReference<>() {})
                                    : List.of()));
        } catch (IOException | IllegalArgumentException | BizException e) {
            throw new IllegalStateException("Invalid stored OpenAPI document", e);
        }
    }

    private Tool operation(
            JsonNode document, JsonNode pathItem, JsonNode operation, String path, String method, String override) {
        require(
                operation.isObject()
                        && path.length() <= 512
                        && path.startsWith("/")
                        && path.matches("/[A-Za-z0-9._~/{}/%-]*")
                        && !Arrays.asList(path.split("/")).contains(".."),
                "Invalid operation path");
        // 记录待绑定的路径占位符。临时替换占位符后，再校验路径是否能构成合法 URI。
        var placeholders = new HashSet<String>();
        VARIABLE.matcher(path).results().forEach(match -> placeholders.add(match.group(1)));
        URI.create(VARIABLE.matcher(path).replaceAll("x"));
        String targetBaseUrl = baseUrl(document, pathItem, operation, override);
        String name = ToolNameAllocator.normalize(operation.path("operationId").asText(method + "_" + path));
        require(!name.isEmpty(), "Empty tool name");
        String description =
                Stream.of(operation.path("summary").asText(), operation.path("description").asText())
                        .filter(s -> !s.isBlank())
                        .distinct()
                        .reduce((a, b) -> a + "\n" + b)
                        .orElse(method.toUpperCase(Locale.ROOT) + " " + path);
        var tags = new LinkedHashSet<String>();
        for (JsonNode tag : operation.path("tags")) {
            require(
                    tag.isTextual() && !tag.asText().isBlank() && tag.asText().length() <= 128,
                    "Invalid operation tag");
            tags.add(tag.asText());
        }
        // MCP 接收一个参数对象。HTTP 请求体放在 body 属性下，内部字段保持原有层级。
        var schema =
                YAML.createObjectNode().put("type", "object").put("additionalProperties", false);
        var properties = schema.putObject("properties");
        var required = schema.putArray("required");
        var bindings = new ArrayList<ToolBinding>();
        if (operation.has("requestBody")) {
            JsonNode body = resolve(document, operation.get("requestBody"), new HashSet<>());
            JsonNode input = body.at("/content/application~1json/schema");
            require(input.isObject(), "Expected application/json request body schema");
            properties.set("body", schema(document, input, new HashSet<>(), 0));
            if (body.path("required").asBoolean()) {
                required.add("body");
            }
            bindings.add(new ToolBinding(
                    "/body", ToolBindingLocationEnum.BODY, "", "{\"mediaType\":\"application/json\"}"));
        }
        // 路径级参数由各操作共享，操作可以按 HTTP 位置和名称覆盖同一声明。
        Map<ParameterKey, JsonNode> parameters = parameters(document, pathItem);
        parameters.putAll(parameters(document, operation));
        addParameterBindings(document, parameters, placeholders, properties, required, bindings);
        require(placeholders.isEmpty(), "Missing path parameter");
        if (required.isEmpty()) {
            schema.remove("required");
        }
        // 此处校验生成的 Schema 本身，工具调用时再用它校验 MCP 实参。
        require(META_SCHEMA.validate(schema).isEmpty(), "Invalid JSON Schema in operation");
        return new Tool(
                name,
                description,
                method.toUpperCase(Locale.ROOT),
                path,
                targetBaseUrl,
                YAML.convertValue(schema, new TypeReference<>() {}),
                List.copyOf(tags),
                bindings,
                callOptions(operation.get(CALL_OPTIONS_EXTENSION)));
    }

    private static Map<String, Object> callOptions(JsonNode extension) {
        if (extension == null) {
            return Map.of();
        }
        require(extension.isObject(), "x-mcp-call-options must be an object");
        Map<String, Object> options = new LinkedHashMap<>();
        // 重导时省略整个扩展会保留旧覆盖值。提供扩展时，未填写的字段用 null 清除旧值。
        for (String name : DownstreamCallOptions.OVERRIDE_NAMES) {
            options.put(name, null);
        }
        var fields = extension.fields();
        while (fields.hasNext()) {
            var field = fields.next();
            String name = field.getKey();
            JsonNode value = field.getValue();
            require(options.containsKey(name), "Unknown x-mcp-call-options field");
            if (!value.isNull()) {
                require(value.isIntegralNumber() && value.canConvertToInt()
                                && DownstreamCallOptions.isValidOverride(name, value.intValue()),
                        "Invalid " + name + " in x-mcp-call-options");
                options.put(name, value.intValue());
            }
        }
        return options;
    }

    private void addParameterBindings(
            JsonNode document,
            Map<ParameterKey, JsonNode> parameters,
            Set<String> placeholders,
            ObjectNode properties,
            ArrayNode required,
            List<ToolBinding> bindings) {
        for (var entry : parameters.entrySet()) {
            ParameterKey key = entry.getKey();
            JsonNode parameter = entry.getValue();
            require(parameter.path("schema").isObject(), "Expected parameter schema");
            JsonNode parameterSchema = schema(document, parameter.get("schema"), new HashSet<>(), 0);
            String serialization = parameterSerialization(key.location(), parameter, parameterSchema);
            if (key.location() == ToolBindingLocationEnum.PATH) {
                // 路径参数必须是必填项，并且要在路由模板中找到对应的占位符。
                require(
                        placeholders.remove(key.name()) && parameter.path("required").asBoolean(),
                        "Invalid path parameter");
            }
            // MCP 参数放在同一个对象里。同名字段加位置前缀，例如 query_id，下游仍接收原名 id。
            String argumentName = key.name();
            while (properties.has(argumentName)) {
                argumentName = key.location().name().toLowerCase(Locale.ROOT) + "_" + argumentName;
            }
            // 调用时通过 JSON Pointer 取值，按其规则转义参数名里的 ~ 和 /。
            String pointer = "/" + argumentName.replace("~", "~0").replace("/", "~1");
            require(pointer.length() <= 512, "Argument pointer too long");
            properties.set(argumentName, parameterSchema);
            if (parameter.path("required").asBoolean()) {
                required.add(argumentName);
            }
            bindings.add(new ToolBinding(pointer, key.location(), key.name(), serialization));
        }
    }

    private static String parameterSerialization(
            ToolBindingLocationEnum location, JsonNode parameter, JsonNode schema) {
        String type = schema.path("type").asText();
        boolean queryArray = location == ToolBindingLocationEnum.QUERY && "array".equals(type);
        require(queryArray || SCALAR_TYPES.contains(type), "Unsupported non-body parameter type");
        require(!parameter.path("allowReserved").asBoolean(), "Unsupported parameter serialization");

        if (!queryArray) {
            String style = switch (location) {
                case PATH, HEADER -> "simple";
                default -> "form";
            };
            require(style.equals(parameter.path("style").asText(style)), "Unsupported parameter serialization");
            return YAML.createObjectNode().put("style", style).toString();
        }

        require(SCALAR_TYPES.contains(schema.path("items").path("type").asText()),
                "Expected scalar items for query array");
        // 导入时补齐数组序列化默认值，调用端据此决定重复查询键还是用分隔符拼接。
        String style = parameter.has("style") ? parameter.path("style").asText() : "form";
        JsonNode explodeOption = parameter.path("explode");
        require(explodeOption.isMissingNode() || explodeOption.isBoolean(), "Expected boolean explode");
        boolean form = "form".equals(style);
        boolean explode = explodeOption.asBoolean(form);
        require(form || (!explode && ("spaceDelimited".equals(style) || "pipeDelimited".equals(style))),
                "Unsupported parameter serialization");
        return YAML.createObjectNode().put("style", style).put("explode", explode).toString();
    }

    /**
     * 区分同名参数在 HTTP 请求中的不同位置。
     *
     * @author LTWind
     * @date 2026/11/21
     */
    private record ParameterKey(ToolBindingLocationEnum location, String name) {}

    private Map<ParameterKey, JsonNode> parameters(JsonNode doc, JsonNode owner) {
        Map<ParameterKey, JsonNode> result = new LinkedHashMap<>();
        for (JsonNode raw : owner.path("parameters")) {
            JsonNode parameter = resolve(doc, raw, new HashSet<>());
            String locationName = parameter.path("in").asText().toUpperCase(Locale.ROOT);
            ToolBindingLocationEnum location;
            try {
                location = ToolBindingLocationEnum.valueOf(locationName);
            } catch (IllegalArgumentException invalidLocation) {
                throw new BizException(INVALID_SPECIFICATION, "Invalid parameter", invalidLocation);
            }
            require(location != ToolBindingLocationEnum.BODY, "Invalid parameter");
            String name = parameter.path("name").asText();
            require(!name.isBlank() && name.length() <= 512, "Invalid parameter");
            if (location == ToolBindingLocationEnum.HEADER || location == ToolBindingLocationEnum.COOKIE) {
                require(
                        name.matches("[!#$%&'*+.^_\u0060|~0-9A-Za-z-]+"),
                        "Invalid header or cookie name");
            }
            if (location == ToolBindingLocationEnum.HEADER) {
                // 请求头名称不区分大小写，统一后再查重并识别保留头。
                name = name.toLowerCase(Locale.ROOT);
                require(
                        !Set.of(
                                        "host",
                                        "content-length",
                                        "transfer-encoding",
                                        "connection",
                                        "cookie",
                                        "authorization",
                                        "proxy-authorization",
                                        "content-type",
                                        "upgrade",
                                        "expect")
                                .contains(name),
                        "Reserved request header");
            }
            require(
                    result.put(new ParameterKey(location, name), parameter) == null,
                    "Duplicate parameter binding");
        }
        return result;
    }

    private String baseUrl(JsonNode doc, JsonNode item, JsonNode operation, String override) {
        // 显式导入地址优先。规范内按操作、路径、文档的顺序查找，各级取首个 server。
        JsonNode server = operation.path("servers").path(0);
        if (server.isMissingNode()) {
            server = item.path("servers").path(0);
        }
        if (server.isMissingNode()) {
            server = doc.path("servers").path(0);
        }
        String raw =
                override != null
                        ? override
                        : server.path("url").asText(Objects.toString(downstreamProperties.baseUrl(), ""));
        URI uri = URI.create(raw);
        // 规范中的相对地址以部署配置为基准，显式导入地址须为绝对地址。
        if (!uri.isAbsolute() && downstreamProperties.baseUrl() != null && override == null) {
            uri = downstreamProperties.baseUrl().resolve(uri);
        }
        require(
                DownstreamProperties.isValidBaseUrl(uri),
                "Expected an absolute HTTP(S) base URL without credentials, query or fragment");
        String base = uri.toASCIIString().replaceFirst("/+$", "");
        require(base.length() <= 1024, "Base URL too long");
        return base;
    }

    private JsonNode schema(JsonNode doc, JsonNode raw, Set<String> ancestors, int depth) {
        require(depth < 64, "Schema nesting too deep");
        // 每个分支只继承当前引用链，允许兄弟字段重复使用同一个 Schema。
        var visited = new HashSet<>(ancestors);
        JsonNode resolved = resolve(doc, raw, visited);
        require(resolved.isObject(), "Expected a schema object");
        // 在副本上展开和转换，保留其他操作也可能引用的原始定义。
        var result = (ObjectNode) resolved.deepCopy();
        for (var fieldNames = result.fieldNames(); fieldNames.hasNext(); ) {
            String keyword = fieldNames.next();
            require(SCHEMA_KEYS.contains(keyword) || keyword.startsWith("x-"), "Unsupported schema keyword");
        }

        if (result.has("properties")) {
            require(result.get("properties").isObject(), "Invalid schema properties");
            var properties = (ObjectNode) result.get("properties");
            for (var fields = properties.fields(); fields.hasNext(); ) {
                var property = fields.next();
                var propertySchema = schema(doc, property.getValue(), visited, depth + 1);
                property.setValue(propertySchema);
            }
        }
        for (String field : List.of("items", "additionalProperties")) {
            if (result.has(field) && !result.get(field).isBoolean()) {
                result.set(field, schema(doc, result.get(field), visited, depth + 1));
            }
        }
        // 将 OpenAPI 3.0 的 nullable 和布尔排他边界转换为 JSON Schema 2020-12 的写法。
        if (result.path("nullable").asBoolean()) {
            require(result.path("type").isTextual(), "Expected a type for nullable schema");
            String type = result.get("type").asText();
            result.putArray("type").add(type).add("null");
        }
        result.remove("nullable");
        for (String bound : List.of("minimum", "maximum")) {
            String keyword =
                    "exclusive" + Character.toUpperCase(bound.charAt(0)) + bound.substring(1);
            if (result.path(keyword).isBoolean()) {
                boolean exclusive = result.remove(keyword).asBoolean();
                if (exclusive) {
                    require(result.path(bound).isNumber(), "Missing exclusive bound");
                    result.set(keyword, result.remove(bound));
                }
            }
        }
        return result;
    }

    private JsonNode resolve(JsonNode doc, JsonNode node, Set<String> visited) {
        // 沿本地引用逐级取节点。重复引用表示当前链成环，深度限制约束展开规模。
        while (node.has("$ref")) {
            String ref = node.path("$ref").asText();
            require(
                    node.size() == 1
                            && ref.startsWith("#/")
                            && visited.add(ref)
                            && visited.size() <= 64,
                    "Expected an acyclic local reference without siblings");
            node = doc.at(ref.substring(1));
            require(!node.isMissingNode(), "Unresolved local reference");
        }
        return node;
    }

    private static void require(boolean valid, String message) {
        if (!valid) {
            throw new BizException(INVALID_SPECIFICATION, message);
        }
    }
}
