package cn.pear.ai.gateway.interfaces.web.response;

/**
 * 封装管理 API 的成功响应。
 *
 * @param code 管理 API 的成功码，固定为 {@code 00000}
 * @param data 接口返回的业务结果，具体结构由接口决定
 *
 * @author LTWind
 * @date 2026/11/20
 */
public record ApiResponse<T>(String code, String message, T data) {

    private static final String SUCCESS_CODE = "00000";

    public static <T> ApiResponse<T> ok(T data) {
        return new ApiResponse<>(SUCCESS_CODE, "ok", data);
    }
}
