package cn.pear.ai.gateway.domain.mcp.constant;

/**
 * MCP 服务端和调试客户端共用的会话头、版本及方法名。
 *
 * @author LTWind
 * @date 2026/11/26
 */
public final class McpProtocolConstants {
    public static final String MCP_SESSION_ID_HEADER = "Mcp-Session-Id";
    public static final String MCP_PROTOCOL_VERSION = "2025-03-26";
    public static final String JSON_RPC_VERSION = "2.0";
    public static final String INITIALIZE_METHOD = "initialize";
    public static final String LIST_TOOLS_METHOD = "tools/list";
    public static final String CALL_TOOL_METHOD = "tools/call";
    public static final String NOTIFICATIONS_METHOD = "notifications/initialized";

    private McpProtocolConstants() {}
}
