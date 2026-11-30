package cn.pear.ai.gateway.interfaces.web.response;

/**
 * 封装管理 API 的错误原因和调用方处理提示。
 *
 * @param errorCode 五位业务错误码，用于区分失败原因
 * @param errorMessage 供接口调用方排查的错误原因
 * @param userTip 面向用户的处理提示
 *
 * @author LTWind
 * @date 2026/11/20
 */
public record ApiErrorResponse(String errorCode, String errorMessage, String userTip) {}
