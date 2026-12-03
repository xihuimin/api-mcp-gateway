package cn.pear.ai.gateway.domain.support.service;

import cn.pear.ai.gateway.domain.support.model.valobj.BoundHttpRequest;
import cn.pear.ai.gateway.domain.support.model.valobj.ToolCallOutcome;

import java.util.Map;

/**
 * 执行一次已绑定的下游请求，按支撑域规则生成公开调用结果。
 *
 * @author LTWind
 * @date 2026/12/03
 */
public interface DownstreamCallService {
    /**
     * 按来源隔离执行请求并转换下游结果。
     *
     * @param sourceId 本次快照的来源标识
     * @param request 已绑定的请求
     * @param options 本次发布生效的调用选项
     * @return 供审计和 MCP 回复使用的结果
     */
    ToolCallOutcome call(long sourceId, BoundHttpRequest request, Map<String, Object> options);
}
