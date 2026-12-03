package cn.pear.ai.gateway.domain.mcp.model.valobj;

import java.util.Map;
import java.util.Optional;

/**
 * 携带调用已注册工具所需的信息。
 *
 * @param name 已注册的工具名称，通用工具名由 tools/list 声明
 * @param arguments 调用方传入的工具参数对象，执行时包含端点 ID 和业务实参
 *
 * @author LTWind
 * @date 2026/11/20
 */
public record McpToolCall(String name, Map<String, Object> arguments) {
    /**
     * 读取 tools/call 的名称和可选 arguments 对象。
     *
     * @param params 已解码的 JSON-RPC 方法参数
     * @return 通过协议结构检查的调用，名称或实参无效时为空
     */
    @SuppressWarnings("unchecked")
    public static Optional<McpToolCall> fromParams(Map<?, ?> params) {
        if (!(params.get("name") instanceof String name) || name.isBlank()) {
            return Optional.empty();
        }
        if (!params.containsKey("arguments")) {
            return Optional.of(new McpToolCall(name, Map.of()));
        }
        if (!(params.get("arguments") instanceof Map<?, ?> arguments)) {
            return Optional.empty();
        }
        // 入参来自已解码的 JSON 对象，键均为字符串。
        return Optional.of(new McpToolCall(name, (Map<String, Object>) arguments));
    }
}
