package cn.pear.ai.gateway.domain.support.model.valobj;

import java.util.List;

/**
 * 工具调用结果中可向客户端公开的失败详情。
 *
 * @param code 稳定错误码
 * @param message 可公开的错误说明
 * @param retryable 客户端是否可考虑重试
 * @param timeoutMs 发生下游超时时的等待配置，单位毫秒，可为空
 * @param retryAfterSeconds 建议等待的秒数，可为空
 * @param invalidFields 已在发布 Schema 中核实的参数路径
 * @author LTWind
 * @date 2026/11/25
 */
public record ToolCallFailure(
        String code,
        String message,
        boolean retryable,
        Long timeoutMs,
        Long retryAfterSeconds,
        List<String> invalidFields) {}
