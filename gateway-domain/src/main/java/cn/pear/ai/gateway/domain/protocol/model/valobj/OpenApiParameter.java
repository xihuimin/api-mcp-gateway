package cn.pear.ai.gateway.domain.protocol.model.valobj;

public record OpenApiParameter(
        ToolBindingLocationEnum location,
        String name,
        java.util.Map<String, Object> schema,
        boolean required,
        String style,
        Boolean explode,
        boolean allowReserved) {}
