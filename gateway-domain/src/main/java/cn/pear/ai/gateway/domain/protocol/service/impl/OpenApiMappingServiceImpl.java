package cn.pear.ai.gateway.domain.protocol.service.impl;

import cn.pear.ai.gateway.domain.protocol.adapter.port.OpenApiDocumentReader;
import cn.pear.ai.gateway.domain.protocol.adapter.port.SchemaValidationPort;
import cn.pear.ai.gateway.domain.protocol.model.aggregate.OpenApiPublication;
import cn.pear.ai.gateway.domain.protocol.model.valobj.BindingSerialization;
import cn.pear.ai.gateway.domain.protocol.model.valobj.OpenApiOperation;
import cn.pear.ai.gateway.domain.protocol.model.valobj.OpenApiParameter;
import cn.pear.ai.gateway.domain.protocol.model.valobj.ToolBinding;
import cn.pear.ai.gateway.domain.protocol.model.valobj.ToolBindingLocationEnum;
import cn.pear.ai.gateway.domain.protocol.model.valobj.ToolDefinition;
import cn.pear.ai.gateway.domain.protocol.model.valobj.ToolRequestDefinition;
import cn.pear.ai.gateway.domain.protocol.policy.ToolNameAllocator;
import cn.pear.ai.gateway.domain.protocol.service.OpenApiMappingService;
import cn.pear.ai.gateway.domain.support.constant.BizErrorCodeEnum;
import cn.pear.ai.gateway.domain.support.exception.BizException;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * 校验 OpenAPI 操作并生成工具的参数绑定和请求定义。
 *
 * @author LTWind
 * @date 2026/12/03
 */
@Service
public class OpenApiMappingServiceImpl implements OpenApiMappingService {
    private final OpenApiDocumentReader openApiDocumentReader;
    private final SchemaValidationPort schemaValidationPort;

    public OpenApiMappingServiceImpl(
            OpenApiDocumentReader openApiDocumentReader, SchemaValidationPort schemaValidationPort) {
        this.openApiDocumentReader = openApiDocumentReader;
        this.schemaValidationPort = schemaValidationPort;
    }

    private static final Set<String> SCALAR_TYPES =
            Set.of("string", "number", "boolean", "integer");
    private static final Pattern VARIABLE = Pattern.compile("\\{([^{}]+)}");

    @Override
    public OpenApiPublication parse(byte[] specification, String baseUrl) {
        var document = openApiDocumentReader.read(specification, baseUrl);
        try (var operations = document.operations()) {
            var tools = operations.map(this::defineTool).toList();
            return new OpenApiPublication(document.version(), tools, document.fallbackBaseUrl());
        } catch (IllegalArgumentException invalid) {
            throw new BizException(BizErrorCodeEnum.INVALID_SPECIFICATION, invalid);
        }
    }

    private ToolDefinition defineTool(OpenApiOperation operation) {
        var route = operation.route();
        String path = route.path();
        require(
                path.length() <= 512
                        && path.matches("/[A-Za-z0-9._~/{}/%-]*")
                        && !Arrays.asList(path.split("/")).contains(".."),
                "Invalid operation path");
        Set<String> placeholders = new HashSet<>();
        VARIABLE.matcher(path).results().forEach(match -> placeholders.add(match.group(1)));
        URI.create(VARIABLE.matcher(path).replaceAll("x"));

        var properties = new LinkedHashMap<String, Object>();
        var required = new ArrayList<String>();
        var bindings = new ArrayList<ToolBinding>();
        if (operation.bodySchema() != null) {
            properties.put("body", operation.bodySchema());
            if (operation.bodyRequired()) {
                required.add("body");
            }
            bindings.add(
                    new ToolBinding(
                            "/body",
                            ToolBindingLocationEnum.BODY,
                            "",
                            new BindingSerialization(null, null, "application/json")));
        }
        for (var parameter : operation.parameters()) {
            if (parameter.location() == ToolBindingLocationEnum.PATH) {
                require(
                        placeholders.remove(parameter.name()) && parameter.required(),
                        "Invalid path parameter");
            }
            String name = parameter.name();
            while (properties.containsKey(name)) {
                name = parameter.location().name().toLowerCase(Locale.ROOT) + "_" + name;
            }
            String pointer = "/" + name.replace("~", "~0").replace("/", "~1");
            require(pointer.length() <= 512, "Argument pointer too long");
            properties.put(name, parameter.schema());
            if (parameter.required()) {
                required.add(name);
            }
            bindings.add(
                    new ToolBinding(
                            pointer,
                            parameter.location(),
                            parameter.name(),
                            parameterSerialization(parameter)));
        }
        require(placeholders.isEmpty(), "Missing path parameter");
        Map<String, Object> schema = new LinkedHashMap<>();
        schema.put("type", "object");
        schema.put("additionalProperties", false);
        schema.put("properties", properties);
        if (!required.isEmpty()) {
            schema.put("required", required);
        }
        schemaValidationPort.validateDefinition(schema);
        var request =
                new ToolRequestDefinition(
                        route.method(),
                        path,
                        operation.baseUrl(),
                        schema,
                        bindings,
                        operation.callOptions());
        String name = ToolNameAllocator.normalize(operation.operationId());
        require(!name.isEmpty(), "Empty tool name");
        String description =
                operation.description().original(route.method(), path);
        return new ToolDefinition(name, description, request, operation.tags());
    }

    private static BindingSerialization parameterSerialization(OpenApiParameter parameter) {
        Object type = parameter.schema().get("type");
        boolean array =
                parameter.location() == ToolBindingLocationEnum.QUERY && "array".equals(type);
        require(
                array || type instanceof String && SCALAR_TYPES.contains(type),
                "Unsupported non-body parameter type");
        require(!parameter.allowReserved(), "Unsupported parameter serialization");
        String defaultStyle =
                switch (parameter.location()) {
                    case PATH, HEADER -> "simple";
                    default -> "form";
                };
        String style = parameter.style() == null ? defaultStyle : parameter.style();
        if (!array) {
            require(defaultStyle.equals(style), "Unsupported parameter serialization");
            return new BindingSerialization(style, null, null);
        }
        require(
                parameter.schema().get("items") instanceof Map<?, ?> items
                        && items.get("type") instanceof String scalar
                        && SCALAR_TYPES.contains(scalar),
                "Expected scalar items for query array");
        boolean form = "form".equals(style);
        boolean explode = parameter.explode() == null ? form : parameter.explode();
        require(
                form
                        || (!explode
                                && ("spaceDelimited".equals(style)
                                        || "pipeDelimited".equals(style))),
                "Unsupported parameter serialization");
        return new BindingSerialization(style, explode, null);
    }

    private static void require(boolean valid, String message) {
        if (!valid) {
            throw new BizException(BizErrorCodeEnum.INVALID_SPECIFICATION, message);
        }
    }
}
