package cn.pear.ai.gateway.domain.support.exception;

import cn.pear.ai.gateway.domain.support.constant.BizErrorCodeEnum;

import java.io.Serial;

/**
 * 在协议转换之前传递业务失败及已验证的审计身份。
 */
public final class BizException extends RuntimeException {
    @Serial
    private static final long serialVersionUID = 1L;

    private final BizErrorCodeEnum errorCode;
    private final Long userId;
    private final Long keyId;

    public BizException(BizErrorCodeEnum errorCode) {
        this(errorCode, errorCode.defaultMessage(), null, null, null);
    }

    public BizException(BizErrorCodeEnum errorCode, Throwable cause) {
        this(errorCode, errorCode.defaultMessage(), cause, null, null);
    }

    public BizException(BizErrorCodeEnum errorCode, String message) {
        this(errorCode, message, null, null, null);
    }

    public BizException(BizErrorCodeEnum errorCode, String message, Throwable cause) {
        this(errorCode, message, cause, null, null);
    }

    public BizException(BizErrorCodeEnum errorCode, long userId, long keyId) {
        this(errorCode, errorCode.defaultMessage(), null, userId, keyId);
    }

    private BizException(BizErrorCodeEnum errorCode, String message, Throwable cause, Long userId, Long keyId) {
        super(message, cause);
        this.errorCode = errorCode;
        this.userId = userId;
        this.keyId = keyId;
    }

    public BizErrorCodeEnum errorCode() {
        return errorCode;
    }

    public Long userId() {
        return userId;
    }

    public Long keyId() {
        return keyId;
    }
}
