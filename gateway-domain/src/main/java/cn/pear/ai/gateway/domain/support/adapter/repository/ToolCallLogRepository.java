package cn.pear.ai.gateway.domain.support.adapter.repository;

import cn.pear.ai.gateway.domain.support.model.valobj.ToolCallAudit;

/**
 * 记录脱敏的工具调用审计。
 *
 * @author LTWind
 * @date 2026/11/21
 */
public interface ToolCallLogRepository {
    /**
     * 写入脱敏的调用结果与耗时。
     *
     * @param entry 脱敏调用审计
     */
    void audit(ToolCallAudit entry);
}
