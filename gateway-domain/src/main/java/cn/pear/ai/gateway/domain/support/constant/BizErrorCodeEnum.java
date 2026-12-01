package cn.pear.ai.gateway.domain.support.constant;

/**
 * 网关错误码及其默认错误说明。
 */
public enum BizErrorCodeEnum {
    // 访问与配置版本冲突（原 AccessException 和 WebErrorCodeEnum）
    UNAUTHENTICATED("A0401", "UNAUTHENTICATED"),
    FORBIDDEN("A0403", "FORBIDDEN"),
    NOT_FOUND("A0404", "NOT_FOUND"),
    /** 提交的网关配置版本已过期。 */
    CONFLICT("A0409", "CONFLICT"),

    // 标识冲突（原 IdentifierConflictException 和 WebErrorCodeEnum）
    IDENTIFIER_CONFLICT("A0409", "Identifier already exists"),

    // OpenAPI 规范校验（原 InvalidToolDefinitionException 和 WebErrorCodeEnum）
    INVALID_SPECIFICATION("A0402", "Invalid OpenAPI document"),

    // 工具额度存储（原 ToolQuotaUnavailableException）
    TOOL_QUOTA_UNAVAILABLE("Tool call quota is unavailable"),

    // MCP 会话存储（原 McpSessionUnavailableException）
    MCP_SESSION_UNAVAILABLE("MCP session store is unavailable"),

    // AI 调试（原 ChatException）
    AI_MODEL_NOT_CONFIGURED("请在后端配置模型名和模型 API Key。"),
    AI_MODEL_REQUEST_FAILED("连接模型服务失败，请检查服务地址并重试。"),
    AI_MCP_KEY_REJECTED("MCP API Key 无效，或未授权给当前网关。"),
    AI_MCP_REQUEST_FAILED("无法连接 MCP 端点，请检查网关服务。"),

    // MCP 调试工具结果（原 McpErrorCodeEnum）
    INVALID_TOOL_ARGUMENTS("模型生成的工具参数不是 JSON 对象。"),
    INVALID_MCP_RESPONSE("MCP 网关未返回有效的工具结果。"),

    // Web 请求校验与兜底响应（原 WebErrorCodeEnum）
    INVALID_REQUEST("A0400", "Invalid request"),
    INTERNAL_ERROR("B0001", "Internal server error");

    private final String code;
    private final String defaultMessage;

    BizErrorCodeEnum(String defaultMessage) {
        this.code = name();
        this.defaultMessage = defaultMessage;
    }

    BizErrorCodeEnum(String code, String defaultMessage) {
        this.code = code;
        this.defaultMessage = defaultMessage;
    }

    public String code() {
        return code;
    }

    public String defaultMessage() {
        return defaultMessage;
    }

    /** 保留原访问异常的分类，供 HTTP 映射和 MCP 审计使用。 */
    public boolean isAccessFailure() {
        return switch (this) {
            case UNAUTHENTICATED, FORBIDDEN, NOT_FOUND, CONFLICT -> true;
            default -> false;
        };
    }

    /** 调试流程可以公开提示并在已执行工具后返回部分结果的失败。 */
    public boolean isChatFailure() {
        return switch (this) {
            case AI_MODEL_NOT_CONFIGURED, AI_MODEL_REQUEST_FAILED, AI_MCP_KEY_REJECTED, AI_MCP_REQUEST_FAILED -> true;
            default -> false;
        };
    }
}
