package cn.pear.ai.gateway.domain.support.model.valobj;

import java.util.Map;

/**
 * 记录调用身份、耗时、执行状态及下游状态码。
 *
 * @author LTWind
 * @date 2026/11/21
 */
public record ToolCallAudit(
        String traceId,
        String gatewayId,
        Long userId,
        Long keyId,
        Long toolId,
        String toolName,
        ToolCallAuditStatusEnum status,
        String errorCode,
        Integer httpStatus,
        long elapsedMs,
        Map<String, Object> requestArguments,
        Integer responseLength) {
    public static ToolCallAudit blocked(
            String traceId, String gatewayId, Long userId, Long keyId, String errorCode, long elapsedMs) {
        return new ToolCallAudit(
                traceId, gatewayId, userId, keyId, null, null,
                ToolCallAuditStatusEnum.BLOCKED, errorCode, null, elapsedMs, null, null);
    }
}
