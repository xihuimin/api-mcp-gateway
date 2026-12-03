package cn.pear.ai.gateway.domain.mcp.model.valobj;

import cn.pear.ai.gateway.domain.protocol.exception.InvalidToolArgumentsException;

import java.util.Map;

/**
 * execute_api 通过外层参数校验后的业务端点和实参。
 *
 * @author LTWind
 * @date 2026/12/03
 */
public record McpEndpointCall(long endpointId, Map<String, Object> arguments) {
    /**
     * 解析 MCP 请求中已经解码为 JSON 对象的参数信封。
     *
     * @param envelope execute_api 的外层字段
     * @return 已校验的端点 ID 和业务实参
     * @throws InvalidToolArgumentsException ID、实参对象或外层字段无效
     */
    @SuppressWarnings("unchecked")
    public static McpEndpointCall from(Map<String, Object> envelope) {
        long id = GenericMcpTools.endpointId(envelope.get("endpoint_id"));
        if (!(envelope.get("arguments") instanceof Map<?, ?> args)) {
            throw new InvalidToolArgumentsException("arguments: supply an object matching the endpoint input schema");
        }
        if (envelope.size() != 2) {
            throw new InvalidToolArgumentsException("execute_api accepts only endpoint_id and arguments");
        }
        return new McpEndpointCall(id, (Map<String, Object>) args);
    }
}
