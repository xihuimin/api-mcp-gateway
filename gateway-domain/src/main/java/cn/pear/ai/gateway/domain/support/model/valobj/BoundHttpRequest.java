package cn.pear.ai.gateway.domain.support.model.valobj;

import java.net.URI;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

public record BoundHttpRequest(
        String method,
        URI uri,
        Map<String, List<String>> headers,
        String body,
        Map<String, Object> callOptions,
        Function<byte[], List<String>> invalidFields) {}
