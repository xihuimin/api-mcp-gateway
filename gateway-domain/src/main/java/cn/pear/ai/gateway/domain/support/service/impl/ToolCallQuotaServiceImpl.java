package cn.pear.ai.gateway.domain.support.service.impl;

import cn.pear.ai.gateway.domain.support.adapter.port.ToolCallQuotaGateway;
import cn.pear.ai.gateway.domain.support.constant.BizErrorCodeEnum;
import cn.pear.ai.gateway.domain.support.exception.BizException;
import cn.pear.ai.gateway.domain.support.model.valobj.ToolCallErrorCodeEnum;
import cn.pear.ai.gateway.domain.support.model.valobj.ToolCallOutcome;
import cn.pear.ai.gateway.domain.support.service.ToolCallQuotaService;
import org.springframework.stereotype.Service;

import java.util.Optional;
import java.util.OptionalLong;

/**
 * 在工具执行前按已授权 Key 的额度请求一次调用配额。
 *
 * @author LTWind
 * @date 2026/12/02
 */
@Service
public class ToolCallQuotaServiceImpl implements ToolCallQuotaService {
    private final ToolCallQuotaGateway toolCallQuotaGateway;

    public ToolCallQuotaServiceImpl(ToolCallQuotaGateway toolCallQuotaGateway) {
        this.toolCallQuotaGateway = toolCallQuotaGateway;
    }

    @Override
    public Optional<ToolCallOutcome> acquire(long keyId, Long hourlyLimit) {
        try {
            OptionalLong retryAfter = toolCallQuotaGateway.tryAcquire(keyId, hourlyLimit);
            if (retryAfter.isEmpty()) {
                return Optional.empty();
            }
            return Optional.of(ToolCallOutcome.quotaFailure(
                    ToolCallErrorCodeEnum.GATEWAY_RATE_LIMITED, retryAfter.getAsLong()));
        } catch (BizException failure) {
            if (failure.errorCode() != BizErrorCodeEnum.TOOL_QUOTA_UNAVAILABLE) {
                throw failure;
            }
            return Optional.of(ToolCallOutcome.quotaFailure(ToolCallErrorCodeEnum.GATEWAY_RATE_LIMIT_UNAVAILABLE, null));
        }
    }
}
