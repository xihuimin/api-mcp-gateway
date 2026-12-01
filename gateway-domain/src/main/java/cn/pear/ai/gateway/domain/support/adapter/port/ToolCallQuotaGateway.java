package cn.pear.ai.gateway.domain.support.adapter.port;

import cn.pear.ai.gateway.domain.support.exception.BizException;

import java.util.OptionalLong;

/**
 * 为一次工具调用占用 API Key 的小时额度。
 *
 * @author LTWind
 * @date 2026/11/25
 */
public interface ToolCallQuotaGateway {
    /**
     * API Key 的额度有余量时计一次。
     *
     * @param keyId 已验证凭据的记录 ID
     * @param keyLimitPerHour 凭据小时上限，空值使用默认额度
     * @return 获准时为空，超额时为距离下一小时的秒数
     * @throws BizException 无法检查或扣除额度，错误码为 TOOL_QUOTA_UNAVAILABLE
     */
    OptionalLong tryAcquire(long keyId, Long keyLimitPerHour);
}
