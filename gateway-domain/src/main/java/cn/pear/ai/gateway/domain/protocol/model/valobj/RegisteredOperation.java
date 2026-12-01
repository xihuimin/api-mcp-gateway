package cn.pear.ai.gateway.domain.protocol.model.valobj;

public record RegisteredOperation(
        long operationId, String method, String path, Long toolId) {}
