package cn.pear.ai.gateway.domain.mcp.model.valobj;

import cn.pear.ai.gateway.domain.protocol.exception.InvalidToolArgumentsException;

import java.util.List;
import java.util.Map;

/**
 * 所有已授权网关共用的 MCP 工具契约。
 *
 * @author LTWind
 * @date 2026/12/03
 */
public final class GenericMcpTools {
    public static final String GET_API_INFO = "get_api_info";
    public static final String EXECUTE_API = "execute_api";
    public static final int DEFAULT_LIMIT = 20;
    public static final int MAX_LIMIT = 100;
    public static final int MAX_FILTER_LENGTH = 256;
    public static final int MAX_CURSOR_LENGTH = 8192;
    private static final Map<String, Object> ID = Map.of("type", "string", "pattern", "^[1-9][0-9]{0,18}$",
            "description", "String endpoint_id returned by the catalog");
    private static final Map<String, Object> FILTER = Map.of("type", "string", "minLength", 1,
            "maxLength", MAX_FILTER_LENGTH, "pattern", "\\S");
    public static final List<McpTool> TOOLS = List.of(
            new McpTool(GET_API_INFO,
                    "Use {} to list available API sources. Search endpoints with source, keyword, tag or limit. "
                            + "Pass next_cursor as cursor to continue. Use endpoint_id alone for the input schema, "
                            + "parameter bindings and response summary.",
                    Map.of("type", "object", "additionalProperties", false,
                            "dependentSchemas", Map.of("endpoint_id", Map.of("maxProperties", 1)),
                            "properties", Map.of(
                            "source", FILTER, "keyword", FILTER, "tag", FILTER, "endpoint_id", ID,
                            "limit", Map.of("type", "integer", "minimum", 1, "maximum", MAX_LIMIT,
                                    "default", DEFAULT_LIMIT),
                            "cursor", Map.of("type", "string", "minLength", 1, "maxLength", MAX_CURSOR_LENGTH,
                                    "description", "Continuation from the previous page")))),
            new McpTool(EXECUTE_API,
                    "Call a published endpoint by its string endpoint_id. Pass its inputs in arguments as defined "
                            + "by get_api_info. If you know the ID and inputs, call this tool directly.",
                    Map.of("type", "object", "additionalProperties", false,
                            "required", List.of("endpoint_id", "arguments"),
                            "properties", Map.of("endpoint_id", ID, "arguments", Map.of("type", "object")))));

    private GenericMcpTools() {}

    /**
     * 读取网关发布的十进制字符串 ID，拒绝数字型、溢出或非规范形式。
     *
     * @param value 客户端传入的 endpoint_id
     * @return 可用于数据库等值查询的正整数
     * @throws IllegalArgumentException ID 格式无效
     */
    public static long endpointId(Object value) {
        if (value instanceof String id && id.matches("[1-9][0-9]{0,18}")
                && (id.length() < 19 || id.compareTo(Long.toString(Long.MAX_VALUE)) <= 0)) {
            return Long.parseLong(id);
        }
        throw new InvalidToolArgumentsException("endpoint_id: supply the string ID returned by get_api_info");
    }
}
