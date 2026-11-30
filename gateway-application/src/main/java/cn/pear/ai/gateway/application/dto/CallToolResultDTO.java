package cn.pear.ai.gateway.application.dto;

import cn.pear.ai.gateway.application.constant.CallToolStatusEnum;

/**
 * 表示应用层的工具调用结果。
 *
 * @param status 工具调用的结果类别，用于将调用拦截、下游失败和参数错误映射到协议及审计
 * @param text 成功时为下游响应正文，工具名或参数无效时为协议错误消息
 * @param failure 工具调用失败或被拦截时可公开的诊断信息
 * @param downstreamStatus 从下游取得的 HTTP 状态码，可为空
 *
 * @author LTWind
 * @date 2026/11/20
 */
public record CallToolResultDTO(
        CallToolStatusEnum status, String text, CallToolFailureDetailDTO failure, Integer downstreamStatus) {

    public CallToolResultDTO(CallToolStatusEnum status, String text) {
        this(status, text, null, null);
    }
}
