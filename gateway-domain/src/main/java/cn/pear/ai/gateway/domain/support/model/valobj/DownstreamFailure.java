package cn.pear.ai.gateway.domain.support.model.valobj;

import java.util.List;

/**
 * 可公开给客户端的下游失败信息。
 *
 * @param code 网关定义的稳定错误码
 * @param retryable 当前工具和错误类别是否允许客户端考虑重试
 * @param timeoutMs 发生超时时的单次请求超时配置，单位毫秒，可为空
 * @param retryAfterSeconds 下游建议的等待秒数，可为空
 * @param invalidFields 已在输入 Schema 中验证的 MCP 参数路径
 *
 * @author LTWind
 * @date 2026/11/24
 */
public record DownstreamFailure(
        DownstreamFailureCodeEnum code,
        boolean retryable,
        Long timeoutMs,
        Long retryAfterSeconds,
        List<String> invalidFields) {}
