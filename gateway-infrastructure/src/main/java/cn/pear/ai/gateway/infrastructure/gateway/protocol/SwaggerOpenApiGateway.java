package cn.pear.ai.gateway.infrastructure.gateway.protocol;

import static cn.pear.ai.gateway.domain.support.constant.BizErrorCodeEnum.INVALID_SPECIFICATION;

import cn.pear.ai.gateway.domain.protocol.adapter.port.OpenApiDocumentReader;
import cn.pear.ai.gateway.domain.protocol.model.valobj.OpenApiDocument;
import cn.pear.ai.gateway.domain.protocol.model.valobj.OpenApiOperation;
import cn.pear.ai.gateway.domain.protocol.model.valobj.OpenApiOriginalOperation;
import cn.pear.ai.gateway.domain.protocol.model.valobj.OpenApiParameter;
import cn.pear.ai.gateway.domain.protocol.model.valobj.OpenApiToolDescription;
import cn.pear.ai.gateway.domain.protocol.model.valobj.OperationRoute;
import cn.pear.ai.gateway.domain.protocol.model.valobj.ToolBindingLocationEnum;
import cn.pear.ai.gateway.domain.support.exception.BizException;
import cn.pear.ai.gateway.domain.support.model.valobj.DownstreamCallOptions;
import cn.pear.ai.gateway.infrastructure.config.support.DownstreamProperties;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;

import java.io.IOException;
import java.net.URI;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.Spliterator;
import java.util.Spliterators;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;

/**
 * 读取 OpenAPI 文档，解析原始 HTTP 操作及其引用。
 *
 * @author LTWind
 * @date 2026/11/20
 */
public class SwaggerOpenApiGateway implements OpenApiDocumentReader {
    private static final ObjectMapper YAML =
            new ObjectMapper(new YAMLFactory())
                    .enable(JsonParser.Feature.STRICT_DUPLICATE_DETECTION);
    private static final Set<String> METHODS =
            Set.of("get", "head", "post", "put", "patch", "delete", "options");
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
    private final URI fallbackBaseUrl;

    public SwaggerOpenApiGateway(URI fallbackBaseUrl) {
        this.fallbackBaseUrl = fallbackBaseUrl;
    }

    @Override
    public OpenApiDocument read(byte[] specification, String baseUrl) {
        try {
            // 直接读取原始 JSON/YAML，保留嵌套约束并在读取时检测重复字段。
            JsonNode doc = YAML.readTree(specification);
            require(
                    doc != null
                            && doc.path("openapi").asText().matches("3\\.[01]\\.\\d+")
                            && doc.path("paths").isObject(),
                    "Expected OpenAPI 3.0 or 3.1 with paths");
            return new SwaggerDocument(doc, baseUrl);
        } catch (IOException | IllegalArgumentException e) {
            throw new BizException(INVALID_SPECIFICATION, e);
        }
    }

    private final class SwaggerDocument implements OpenApiDocument {
        private final JsonNode doc;
        private final String baseUrl;

        private SwaggerDocument(JsonNode doc, String baseUrl) {
            this.doc = doc;
            this.baseUrl = baseUrl;
        }

        @Override
        public Stream<OpenApiOperation> operations() {
            return fields(doc.path("paths"))
                    .filter(path -> !path.getKey().startsWith("x-"))
                    .flatMap(path -> {
                        JsonNode item = resolve(doc, path.getValue(), new HashSet<>());
                        require(item.isObject() && path.getKey().startsWith("/"), "Invalid path item");
                        return fields(item)
                                .filter(entry -> METHODS.contains(entry.getKey()))
                                .map(entry -> operation(doc, item, entry.getValue(),
                                        path.getKey(), entry.getKey(), baseUrl));
                    });
        }

        @Override
        public String version() {
            // Swagger 检查文档元数据，操作和引用以原始节点为准。
            var options = new io.swagger.v3.parser.core.models.ParseOptions();
            options.setResolve(false);
            options.setValidateExternalRefs(false);
            var parsed =
                    new io.swagger.v3.parser.util.OpenAPIDeserializer()
                            .deserialize(doc, null, options);
            require(
                    parsed.getOpenAPI() != null && parsed.getOpenAPI().getInfo() != null,
                    "Invalid OpenAPI document metadata");
            return parsed.getOpenAPI().getOpenapi();
        }

        @Override
        public String fallbackBaseUrl() {
            return baseUrl == null ? Objects.toString(SwaggerOpenApiGateway.this.fallbackBaseUrl, null) : null;
        }
    }

    private static Stream<Map.Entry<String, JsonNode>> fields(JsonNode node) {
        return StreamSupport.stream(
                Spliterators.spliteratorUnknownSize(node.fields(), Spliterator.ORDERED), false);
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

    @Override
    public Map<String, Object> responseSummary(byte[] specification, String method, String path) {
        try {
            JsonNode doc = YAML.readTree(specification);
            JsonNode item = resolve(doc, doc.path("paths").path(path), new HashSet<>());
            JsonNode responses = item.path(method.toLowerCase(Locale.ROOT)).path("responses");
            Map<String, Object> result = new LinkedHashMap<>();
            responses.fields().forEachRemaining(entry -> {
                if (entry.getKey().startsWith("x-")) {
                    return;
                }
                JsonNode response = responseReference(doc, entry.getValue());
                Map<String, Object> summary = new LinkedHashMap<>();
                if (response.has("description")) {
                    summary.put("description", response.path("description").asText());
                }
                Map<String, Object> content = new LinkedHashMap<>();
                response.path("content").fields().forEachRemaining(media -> {
                    JsonNode schema = media.getValue().path("schema");
                    if (!schema.isMissingNode()) {
                        content.put(media.getKey(), responseShape(doc, schema));
                    }
                });
                if (!content.isEmpty()) {
                    summary.put("content", content);
                }
                if (!summary.isEmpty()) {
                    result.put(entry.getKey(), summary);
                }
            });
            return result;
        } catch (IOException e) {
            throw new IllegalStateException("Invalid stored OpenAPI document", e);
        }
    }

    private Map<String, Object> responseShape(JsonNode doc, JsonNode raw) {
        JsonNode schema = responseReference(doc, raw);
        Map<String, Object> shape = new LinkedHashMap<>();
        for (String key : List.of("type", "format", "required", "$ref")) {
            if (schema.has(key)) {
                shape.put(key, YAML.convertValue(schema.get(key), Object.class));
            }
        }
        if (schema.has("properties")) {
            shape.put("properties", fields(schema.get("properties")).map(Map.Entry::getKey).toList());
        }
        if (schema.has("items")) {
            JsonNode items = responseReference(doc, schema.path("items"));
            shape.put("items", items.has("properties")
                    ? Map.of("properties", fields(items.path("properties")).map(Map.Entry::getKey).toList())
                    : Map.of("type", items.path("type").asText("any")));
        }
        for (String key : List.of("allOf", "oneOf", "anyOf")) {
            if (schema.path(key).isArray()) {
                List<Object> variants = new ArrayList<>();
                for (JsonNode variant : schema.path(key)) {
                    variants.add(variant.path("$ref").asText(variant.path("type").asText("any")));
                }
                shape.put(key, variants);
            }
        }
        return shape;
    }

    // 响应规范允许递归模型。仅解析本地引用链，遇到环或外部引用时保留引用本身。
    private JsonNode responseReference(JsonNode doc, JsonNode node) {
        Set<String> visited = new HashSet<>();
        while (node.path("$ref").isTextual()) {
            String ref = node.get("$ref").asText();
            if (!ref.startsWith("#/") || !visited.add(ref)) {
                break;
            }
            JsonNode next = doc.at(ref.substring(1));
            if (next.isMissingNode()) {
                break;
            }
            node = next;
        }
        return node;
    }

    private OpenApiOperation operation(
            JsonNode document,
            JsonNode pathItem,
            JsonNode operation,
            String path,
            String method,
            String override) {
        require(operation.isObject(), "Invalid operation path");
        String targetBaseUrl = baseUrl(document, pathItem, operation, override);
        var tags = new LinkedHashSet<String>();
        for (JsonNode tag : operation.path("tags")) {
            require(
                    tag.isTextual() && !tag.asText().isBlank() && tag.asText().length() <= 128,
                    "Invalid operation tag");
            tags.add(tag.asText());
        }
        Map<String, Object> bodySchema = null;
        boolean bodyRequired = false;
        if (operation.has("requestBody")) {
            JsonNode body = resolve(document, operation.get("requestBody"), new HashSet<>());
            JsonNode input = body.at("/content/application~1json/schema");
            require(input.isObject(), "Expected application/json request body schema");
            bodySchema =
                    YAML.convertValue(
                            schema(document, input, new HashSet<>(), 0), new TypeReference<>() {});
            bodyRequired = body.path("required").asBoolean();
        }
        var parameters = parameters(document, pathItem);
        parameters.putAll(parameters(document, operation));
        List<OpenApiParameter> resolved = new ArrayList<>();
        parameters.forEach(
                (key, parameter) -> {
                    require(parameter.path("schema").isObject(), "Expected parameter schema");
                    JsonNode input = schema(document, parameter.get("schema"), new HashSet<>(), 0);
                    JsonNode explode = parameter.path("explode");
                    if ("array".equals(input.path("type").asText())) {
                        require(
                                explode.isMissingNode() || explode.isBoolean(),
                                "Expected boolean explode");
                    }
                    resolved.add(
                            new OpenApiParameter(
                                    key.location(),
                                    key.name(),
                                    YAML.convertValue(input, new TypeReference<>() {}),
                                    parameter.path("required").asBoolean(),
                                    "array".equals(input.path("type").asText()) && parameter.has("style")
                                            ? parameter.get("style").asText()
                                            : parameter.path("style").asText(null),
                                    explode.isBoolean() ? explode.booleanValue() : null,
                                    parameter.path("allowReserved").asBoolean()));
                });
        var text =
                new OpenApiToolDescription(
                        operation.path("summary").asText(), operation.path("description").asText());
        return new OpenApiOperation(
                new OperationRoute(method.toUpperCase(Locale.ROOT), path),
                operation.path("operationId").asText(method + "_" + path),
                targetBaseUrl,
                text,
                List.copyOf(tags),
                resolved,
                bodySchema,
                bodyRequired,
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
                require(
                        value.isIntegralNumber()
                                && value.canConvertToInt()
                                && DownstreamCallOptions.isValidOverride(name, value.intValue()),
                        "Invalid " + name + " in x-mcp-call-options");
                options.put(name, value.intValue());
            }
        }
        return options;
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
            if (location == ToolBindingLocationEnum.HEADER
                    || location == ToolBindingLocationEnum.COOKIE) {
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
                        : server.path("url").asText(Objects.toString(fallbackBaseUrl, ""));
        URI uri = URI.create(raw);
        // 规范中的相对地址以部署配置为基准，显式导入地址须为绝对地址。
        if (!uri.isAbsolute() && fallbackBaseUrl != null && override == null) {
            uri = fallbackBaseUrl.resolve(uri);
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
            require(
                    SCHEMA_KEYS.contains(keyword) || keyword.startsWith("x-"),
                    "Unsupported schema keyword");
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
