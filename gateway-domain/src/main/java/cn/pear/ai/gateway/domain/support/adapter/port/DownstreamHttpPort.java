package cn.pear.ai.gateway.domain.support.adapter.port;

import cn.pear.ai.gateway.domain.support.model.valobj.BoundHttpRequest;
import cn.pear.ai.gateway.domain.support.model.valobj.DownstreamResult;

import java.util.Map;

/**
 * 按来源和目标实施隔离、重试与超时，发送已绑定的 HTTP 请求。
 *
 * @author LTWind
 * @date 2026/12/01
 */
public interface DownstreamHttpPort {
    /**
     * 发送一次受治理的下游调用。
     *
     * @param sourceId 用于来源熔断的来源主键
     * @param request 已绑定的请求
     * @param overrides 操作覆盖的调用选项
     * @return 有界且已脱敏的下游结果
     */
    DownstreamResult send(long sourceId, BoundHttpRequest request, Map<String, Object> overrides);
}
