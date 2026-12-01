package cn.pear.ai.gateway.domain.support.model.valobj;

import java.util.List;

/**
 * 保存下游执行结果和已取得的 HTTP 状态码。
 *
 * @param text 成功时的响应正文
 * @param httpStatus 已取得的下游 HTTP 状态码，可为空
 * @param failure 下游失败详情，成功时为空
 *
 * @author LTWind
 * @date 2026/11/20
 */
public record DownstreamResult(String text, Integer httpStatus, DownstreamFailure failure) {
    public DownstreamResult(boolean error, String text, Integer httpStatus) {
        this(text, httpStatus, error ? new DownstreamFailure(
                httpStatus == null
                        ? DownstreamFailureCodeEnum.DOWNSTREAM_REQUEST_FAILED
                        : DownstreamFailureCodeEnum.forHttpStatus(httpStatus),
                false, null, null, List.of()) : null);
    }

    public boolean error() {
        return failure != null;
    }
}
