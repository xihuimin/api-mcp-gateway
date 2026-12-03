package cn.pear.ai.gateway.domain.support.model.valobj;

import java.util.List;

/**
 * 一次工具调用的执行结果，供调用审计和协议回复共用。
 *
 * @param status 工具调用的结果类别，用于将调用拦截、下游失败和参数错误映射到协议及审计
 * @param text 成功时为下游响应正文，工具名或参数无效时为协议错误消息
 * @param failure 工具调用失败或被拦截时可公开的诊断信息
 * @param downstreamStatus 从下游取得的 HTTP 状态码，可为空
 *
 * @author LTWind
 * @date 2026/11/20
 */
public record ToolCallOutcome(
        CallToolStatusEnum status, String text, ToolCallFailure failure, Integer downstreamStatus) {

    public ToolCallOutcome(CallToolStatusEnum status, String text) {
        this(status, text, null, null);
    }

    public static ToolCallOutcome unknownTool() {
        return new ToolCallOutcome(CallToolStatusEnum.UNKNOWN_TOOL, "Unknown tool");
    }

    public static ToolCallOutcome unavailableEndpoint() {
        return new ToolCallOutcome(CallToolStatusEnum.UNKNOWN_TOOL, "Endpoint unavailable");
    }

    public static ToolCallOutcome invalidArguments(String hint) {
        return new ToolCallOutcome(CallToolStatusEnum.INVALID_ARGUMENTS, hint);
    }

    public static ToolCallOutcome invalidArguments() {
        return new ToolCallOutcome(CallToolStatusEnum.INVALID_ARGUMENTS, "Invalid tool arguments");
    }

    public ToolCallAuditStatusEnum auditStatus() {
        return switch (status) {
            case SUCCESS -> ToolCallAuditStatusEnum.SUCCESS;
            case DOWNSTREAM_ERROR -> ToolCallAuditStatusEnum.FAILED;
            case RATE_LIMITED -> ToolCallAuditStatusEnum.RATE_LIMITED;
            case UNKNOWN_TOOL, INVALID_ARGUMENTS, CALL_BLOCKED -> ToolCallAuditStatusEnum.BLOCKED;
        };
    }

    public String errorCode() {
        return switch (status) {
            case SUCCESS -> null;
            case UNKNOWN_TOOL, INVALID_ARGUMENTS -> status.name();
            case RATE_LIMITED, CALL_BLOCKED, DOWNSTREAM_ERROR -> failure.code();
        };
    }

    /**
     * 将一次下游响应转换为工具执行结果。
     *
     * @param response 已脱敏的下游结果
     * @return 包含公开失败详情或成功文本的调用结果
     */
    public static ToolCallOutcome fromDownstream(DownstreamResult response) {
        if (!response.error()) {
            return new ToolCallOutcome(
                    CallToolStatusEnum.SUCCESS, response.text(), null, response.httpStatus());
        }
        DownstreamFailure failure = response.failure();
        ToolCallFailure detail = new ToolCallFailure(
                failure.code().name(), failure.code().message(), failure.retryable(),
                failure.timeoutMs(), failure.retryAfterSeconds(), failure.invalidFields());
        CallToolStatusEnum callStatus =
                switch (failure.code()) {
                    case DOWNSTREAM_CIRCUIT_OPEN -> CallToolStatusEnum.CALL_BLOCKED;
                    default -> CallToolStatusEnum.DOWNSTREAM_ERROR;
                };
        return new ToolCallOutcome(callStatus, null, detail, response.httpStatus());
    }

    /**
     * 产生本次额度检查的 MCP 拦截结果。
     *
     * @param code 额度已用尽或额度服务不可用的原因
     * @param retryAfterSeconds 下次可尝试的等待秒数，未知时为空
     * @return 保留可重试提示的 MCP 结果
     */
    public static ToolCallOutcome quotaFailure(ToolCallErrorCodeEnum code, Long retryAfterSeconds) {
        ToolCallFailure failure = new ToolCallFailure(code.name(), code.message(), true, null, retryAfterSeconds, List.of());
        CallToolStatusEnum status = code == ToolCallErrorCodeEnum.GATEWAY_RATE_LIMITED
                ? CallToolStatusEnum.RATE_LIMITED : CallToolStatusEnum.CALL_BLOCKED;
        return new ToolCallOutcome(status, null, failure, null);
    }
}
