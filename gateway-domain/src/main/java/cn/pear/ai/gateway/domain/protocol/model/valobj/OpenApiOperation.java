package cn.pear.ai.gateway.domain.protocol.model.valobj;

public record OpenApiOperation(
        OperationRoute route,
        String operationId,
        String baseUrl,
        OpenApiToolDescription description,
        java.util.List<String> tags,
        java.util.List<OpenApiParameter> parameters,
        java.util.Map<String, Object> bodySchema,
        boolean bodyRequired,
        java.util.Map<String, Object> callOptions) {}
