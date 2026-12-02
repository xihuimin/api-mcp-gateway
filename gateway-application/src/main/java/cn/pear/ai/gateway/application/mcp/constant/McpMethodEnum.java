package cn.pear.ai.gateway.application.mcp.constant;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 网关支持的 MCP 方法，value 对应 JSON-RPC 消息中的 method 字段。
 *
 * @author LTWind
 * @date 2026/11/26
 */
@Getter
@RequiredArgsConstructor
public enum McpMethodEnum {
    INITIALIZE("initialize"),
    NOTIFICATIONS_INITIALIZED("notifications/initialized"),
    PING("ping"),
    LIST_TOOLS("tools/list"),
    CALL_TOOL("tools/call");

    private final String value;
}
