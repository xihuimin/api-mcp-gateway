package cn.pear.ai.gateway.domain.mcp.model.valobj;

/**
 * 调用结果及管理台显示的诊断字段。
 *
 * @param text 工具返回内容或安全的错误说明
 * @param error 工具调用是否失败
 * @param errorCode MCP 或下游错误码，可为空
 *
 * @author LTWind
 * @date 2026/11/25
 */
public record McpCallResult(String text, boolean error, String errorCode) {}
