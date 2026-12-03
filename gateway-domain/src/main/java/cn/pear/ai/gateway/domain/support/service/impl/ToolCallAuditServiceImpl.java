package cn.pear.ai.gateway.domain.support.service.impl;

import cn.pear.ai.gateway.domain.support.adapter.repository.ToolCallLogRepository;
import cn.pear.ai.gateway.domain.support.model.valobj.ToolCallAudit;
import cn.pear.ai.gateway.domain.support.model.valobj.ToolCallAuditStatusEnum;
import cn.pear.ai.gateway.domain.support.model.valobj.ToolCallOutcome;
import cn.pear.ai.gateway.domain.support.policy.LogIdentifier;
import cn.pear.ai.gateway.domain.support.policy.ToolCallAuditPolicy;
import cn.pear.ai.gateway.domain.support.service.ToolCallAuditService;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.Set;

/**
 * 记录工具调用审计，保留拒绝原因。
 *
 * @author LTWind
 * @date 2026/12/02
 */
@Service
public class ToolCallAuditServiceImpl implements ToolCallAuditService {
    private final ToolCallLogRepository toolCallLogRepository;
    private final ToolCallAuditPolicy toolCallAuditPolicy;

    public ToolCallAuditServiceImpl(ToolCallLogRepository toolCallLogRepository,
            ToolCallAuditPolicy toolCallAuditPolicy) {
        this.toolCallLogRepository = toolCallLogRepository;
        this.toolCallAuditPolicy = toolCallAuditPolicy;
    }

    @Override
    public void record(Call call, ToolCallOutcome outcome, Map<String, Object> arguments, Set<String> sensitiveArguments) {
        ToolCallAuditStatusEnum status = outcome.auditStatus();
        Map<String, Object> captured = status == ToolCallAuditStatusEnum.SUCCESS || status == ToolCallAuditStatusEnum.FAILED
                ? toolCallAuditPolicy.requestArguments(arguments, sensitiveArguments) : null;
        Integer length = status == ToolCallAuditStatusEnum.SUCCESS ? toolCallAuditPolicy.responseLength(outcome.text()) : null;
        toolCallLogRepository.audit(new ToolCallAudit(call.traceId(), call.gateway(), call.userId(), call.keyId(),
                call.toolId(), call.toolName(), status, outcome.errorCode(), outcome.downstreamStatus(), captured, length));
    }

    @Override
    public void recordBlocked(String traceId, String gateway, Long userId, Long keyId, String reason) {
        toolCallLogRepository.audit(ToolCallAudit.blocked(
                traceId, auditGateway(gateway), userId, keyId, reason));
    }

    private static String auditGateway(String gateway) {
        String safe = LogIdentifier.safe(gateway);
        return safe == null ? "[REDACTED]" : safe;
    }

}
