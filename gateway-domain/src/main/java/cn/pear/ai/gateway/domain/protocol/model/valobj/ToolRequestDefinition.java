package cn.pear.ai.gateway.domain.protocol.model.valobj;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

public record ToolRequestDefinition(
        String method,
        String path,
        String baseUrl,
        Map<String, Object> inputSchema,
        List<ToolBinding> bindings,
        Map<String, Object> callOptions) {
    public ToolRequestDefinition {
        inputSchema = freeze(inputSchema);
        bindings = List.copyOf(bindings);
        callOptions = freeze(callOptions);
    }

    public java.util.Set<String> sensitiveArguments() {
        return bindings.stream()
                .filter(
                        b ->
                                b.location() == ToolBindingLocationEnum.HEADER
                                        || b.location() == ToolBindingLocationEnum.COOKIE)
                .map(b -> b.argumentPath().substring(1).replace("~1", "/").replace("~0", "~"))
                .collect(Collectors.toSet());
    }

    private static <K> Map<K, Object> freeze(Map<K, ?> source) {
        var copy = new LinkedHashMap<K, Object>();
        source.forEach((key, value) -> copy.put(key, freezeValue(value)));
        return Collections.unmodifiableMap(copy);
    }

    private static Object freezeValue(Object value) {
        if (value instanceof Map<?, ?> map) {
            return freeze(map);
        }
        if (value instanceof List<?> list) {
            return list.stream().map(ToolRequestDefinition::freezeValue).toList();
        }
        return value;
    }
}
