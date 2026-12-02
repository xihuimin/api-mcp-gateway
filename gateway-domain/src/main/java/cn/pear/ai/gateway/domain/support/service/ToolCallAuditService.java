package cn.pear.ai.gateway.domain.support.service;

import cn.pear.ai.gateway.domain.support.model.valobj.ToolCallOutcome;

import java.util.Map;
import java.util.Set;

/**
 * 记录工具调用审计，保留拒绝原因。
 *
 * @author LTWind
 * @date 2026/12/02
 */
public interface ToolCallAuditService {
    /** 本次调用可记录的标识，工具未找到时 toolId 为空。 */
    record Call(String traceId, String gateway, long userId, long keyId, Long toolId, String toolName) {}

    /** 根据执行结果分类，按采集策略写入一条脱敏审计。 */
    void record(Call call, ToolCallOutcome outcome, Map<String, Object> arguments, Set<String> sensitiveArguments);

    /**
     * 记录在鉴权、会话或参数校验阶段被拦截的工具调用。
     *
     * @param traceId 本次请求的追踪标识
     * @param gateway 客户端请求的网关标识
     * @param userId 已识别的用户，可能为空
     * @param keyId 已识别的 Key，可能为空
     * @param reason 供审计查询使用的稳定原因码
     */
    void recordBlocked(String traceId, String gateway, Long userId, Long keyId, String reason);
}
