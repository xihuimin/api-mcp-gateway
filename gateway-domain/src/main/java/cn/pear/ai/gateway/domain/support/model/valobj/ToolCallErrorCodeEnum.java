package cn.pear.ai.gateway.domain.support.model.valobj;

/**
 * 工具额度相关的公开失败原因。枚举名称用于 MCP 响应和调用审计。
 *
 * @author LTWind
 * @date 2026/11/26
 */
public enum ToolCallErrorCodeEnum {
    /** API Key 的小时额度已耗尽。 */
    GATEWAY_RATE_LIMITED("The API Key's hourly tool call quota is exhausted."),
    /** 额度存储暂时不可用。 */
    GATEWAY_RATE_LIMIT_UNAVAILABLE("The tool call quota is temporarily unavailable.");

    private final String message;

    ToolCallErrorCodeEnum(String message) {
        this.message = message;
    }

    public String message() {
        return message;
    }
}
