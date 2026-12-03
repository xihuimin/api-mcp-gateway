package cn.pear.ai.gateway.interfaces.web.controller;

import cn.pear.ai.gateway.domain.support.constant.BizErrorCodeEnum;
import cn.pear.ai.gateway.domain.support.exception.BizException;
import cn.pear.ai.gateway.interfaces.web.response.ApiErrorResponse;

import jakarta.servlet.http.HttpServletRequest;

import lombok.extern.slf4j.Slf4j;

import org.springframework.core.NestedExceptionUtils;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.HandlerMapping;

/**
 * 将应用和校验异常转换为错误响应。
 *
 * @author LTWind
 * @date 2026/11/21
 */
@RestControllerAdvice
@Slf4j
public class GatewayGlobalException {
    private static final String CHECK_ACCESS_TIP = "Check credentials and access.";

    /**
     * 将管理接口和 MCP 端点的业务失败映射为 HTTP 错误。
     *
     * @param failure 当前操作抛出的业务异常
     * @param request 用于记录匹配路由的当前 HTTP 请求
     * @return 当前协议约定的 HTTP 错误响应
     */
    @ExceptionHandler(BizException.class)
    public ResponseEntity<ApiErrorResponse> business(BizException failure, HttpServletRequest request) {
        return switch (failure.errorCode()) {
            case UNAUTHENTICATED ->
                    accessError(failure, request, HttpStatus.UNAUTHORIZED, CHECK_ACCESS_TIP);
            case FORBIDDEN ->
                    accessError(failure, request, HttpStatus.FORBIDDEN, CHECK_ACCESS_TIP);
            case NOT_FOUND -> accessError(failure, request, HttpStatus.NOT_FOUND,
                    "Check the requested identifier.");
            case CONFLICT -> accessError(failure, request, HttpStatus.CONFLICT,
                    "Reload the gateway configuration and retry with its current version.");
            case IDENTIFIER_CONFLICT -> ResponseEntity.status(HttpStatus.CONFLICT).body(new ApiErrorResponse(
                    failure.errorCode().code(), failure.getMessage(), "Choose another identifier."));
            case INVALID_SPECIFICATION -> {
                String code = failure.errorCode().code();
                log.info("OpenAPI import rejected: errorCode={}", code);
                yield ResponseEntity.badRequest().body(
                        new ApiErrorResponse(code, failure.getMessage(), "Check the source definition."));
            }
            case MCP_SESSION_UNAVAILABLE -> ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).build();
            case AI_MODEL_NOT_CONFIGURED -> debugFailure(failure, HttpStatus.SERVICE_UNAVAILABLE);
            case AI_MCP_KEY_REJECTED -> debugFailure(failure, HttpStatus.BAD_REQUEST);
            case AI_MODEL_REQUEST_FAILED, AI_MCP_REQUEST_FAILED -> debugFailure(failure, HttpStatus.BAD_GATEWAY);
            case INVALID_REQUEST -> invalid();
            case TOOL_QUOTA_UNAVAILABLE, INVALID_TOOL_ARGUMENTS, INVALID_MCP_RESPONSE, INTERNAL_ERROR ->
                    unexpected(failure, request);
        };
    }

    private ResponseEntity<ApiErrorResponse> accessError(
            BizException failure, HttpServletRequest request, HttpStatus status, String userTip) {
        log.info(
                "Gateway request rejected: route={}, reason={}, userId={}, keyId={}",
                request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE),
                failure.errorCode(), failure.userId(), failure.keyId());
        // 固定鉴权错误的媒体类型，使只接受 SSE 的客户端也能收到原始 HTTP 状态。
        return ResponseEntity.status(status).contentType(MediaType.APPLICATION_JSON)
                .body(new ApiErrorResponse(failure.errorCode().code(), failure.getMessage(), userTip));
    }

    private ResponseEntity<ApiErrorResponse> debugFailure(BizException failure, HttpStatus status) {
        return ResponseEntity.status(status).body(new ApiErrorResponse(
                failure.errorCode().code(), failure.getMessage(), "检查调试配置后重试。"));
    }

    /**
     * 处理端点不支持的请求 Content-Type。
     *
     * @return HTTP 415 空响应
     */
    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<Void> unsupportedMediaType() {
        return ResponseEntity.status(415).build();
    }

    @ExceptionHandler({
        MethodArgumentNotValidException.class,
        IllegalArgumentException.class,
        HttpMessageNotReadableException.class
    })
    public ResponseEntity<ApiErrorResponse> invalid() {
        BizErrorCodeEnum error = BizErrorCodeEnum.INVALID_REQUEST;
        return ResponseEntity.badRequest()
                .body(new ApiErrorResponse(error.code(), error.defaultMessage(), "Check the request fields."));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiErrorResponse> unexpected(Exception e, HttpServletRequest request) {
        Throwable cause = NestedExceptionUtils.getMostSpecificCause(e);
        // 异常消息可能包含请求数据，日志中只保留异常类型和根因栈帧。
        StringBuilder rootCauseStack = new StringBuilder(cause.getClass().getName());
        for (StackTraceElement frame : cause.getStackTrace()) {
            rootCauseStack.append(System.lineSeparator()).append("\tat ").append(frame);
        }
        log.error(
                "Gateway request failed: route={}, exception={}, rootCause={}",
                request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE),
                e.getClass().getName(), rootCauseStack);
        BizErrorCodeEnum error = BizErrorCodeEnum.INTERNAL_ERROR;
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(new ApiErrorResponse(
                        error.code(), error.defaultMessage(), "Try again later or contact the administrator."));
    }
}
