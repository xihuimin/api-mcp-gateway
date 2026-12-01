package cn.pear.ai.gateway.domain.support.model.valobj;

/**
 * 定义下游失败的错误码和可公开说明。
 *
 * @author LTWind
 * @date 2026/11/24
 */
public enum DownstreamFailureCodeEnum {
    /** 下游请求超过单次调用的等待时间。 */
    DOWNSTREAM_TIMEOUT("Waiting for the downstream response timed out."),
    /** 无法建立到下游的连接。 */
    DOWNSTREAM_CONNECTION_FAILED("Could not connect to the downstream service."),
    /** 下游拒绝调用请求中的输入。 */
    DOWNSTREAM_INVALID_INPUT("The downstream service rejected the request. Check the tool arguments."),
    /** 下游拒绝网关的访问。 */
    DOWNSTREAM_ACCESS_DENIED(
            "The downstream service denied access. Check the gateway's downstream credentials or permissions."),
    /** 下游要求限制请求频率。 */
    DOWNSTREAM_RATE_LIMITED("The downstream service rate-limited the request."),
    /** 规范来源的熔断器暂时拒绝新请求。 */
    DOWNSTREAM_CIRCUIT_OPEN("The downstream circuit is open. Try again later."),
    /** 下游返回其他失败 HTTP 状态码。 */
    DOWNSTREAM_HTTP_ERROR("The downstream service returned an unsuccessful HTTP status."),
    /** 当前线程被中断，调用停止等待。 */
    DOWNSTREAM_INTERRUPTED("The downstream request was interrupted."),
    /** 未能取得响应，且无法确定更具体的原因。 */
    DOWNSTREAM_REQUEST_FAILED("The downstream request failed before a complete response was received.");

    private final String message;

    DownstreamFailureCodeEnum(String message) {
        this.message = message;
    }

    public String message() {
        return message;
    }

    public static DownstreamFailureCodeEnum forHttpStatus(int status) {
        return switch (status) {
            case 400, 422 -> DOWNSTREAM_INVALID_INPUT;
            case 401, 403 -> DOWNSTREAM_ACCESS_DENIED;
            case 429 -> DOWNSTREAM_RATE_LIMITED;
            default -> DOWNSTREAM_HTTP_ERROR;
        };
    }
}
