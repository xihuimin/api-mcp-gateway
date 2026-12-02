package cn.pear.ai.gateway.domain.protocol.model.valobj;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 一次调用读取的不可变协议定义，保留发布时的目标、输入约束、参数绑定与操作选项。
 *
 * @param method 下游 HTTP 方法
 * @param path 路径模板
 * @param baseUrl 下游目标基础地址
 * @param inputSchema 输入 JSON Schema
 * @param bindings 按发布顺序保存的参数绑定
 * @param callOptions 已合并的目标默认选项和操作覆盖值
 *
 * @author LTWind
 * @date 2026/12/01
 */
public record ToolRequestDefinition(String method, String path, String baseUrl, Map<String, Object> inputSchema,
        List<ToolBinding> bindings, Map<String, Object> callOptions) {
    public ToolRequestDefinition {
        inputSchema = freezeObject(inputSchema);
        bindings = List.copyOf(bindings);
        callOptions = freezeObject(callOptions);
    }

    private static Map<String, Object> freezeObject(Map<String, Object> source) {
        Map<String, Object> result = new LinkedHashMap<>();
        source.forEach((key, value) -> result.put(key, freeze(value)));
        return Collections.unmodifiableMap(result);
    }

    private static Object freeze(Object value) {
        if (value instanceof Map<?, ?> map) {
            Map<Object, Object> copy = new LinkedHashMap<>();
            map.forEach((key, item) -> copy.put(key, freeze(item)));
            return Collections.unmodifiableMap(copy);
        }
        if (value instanceof List<?> list) {
            return list.stream().map(ToolRequestDefinition::freeze).toList();
        }
        return value;
    }
}
