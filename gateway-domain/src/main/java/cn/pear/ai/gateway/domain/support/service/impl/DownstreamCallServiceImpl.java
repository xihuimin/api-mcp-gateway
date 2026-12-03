package cn.pear.ai.gateway.domain.support.service.impl;

import cn.pear.ai.gateway.domain.support.adapter.port.DownstreamHttpPort;
import cn.pear.ai.gateway.domain.support.model.valobj.BoundHttpRequest;
import cn.pear.ai.gateway.domain.support.model.valobj.ToolCallOutcome;
import cn.pear.ai.gateway.domain.support.service.DownstreamCallService;
import org.springframework.stereotype.Service;

import java.util.Map;

/**
 * 通过支撑域端口访问下游，将其响应转换成成功、拦截或下游失败。
 *
 * @author LTWind
 * @date 2026/12/03
 */
@Service
public class DownstreamCallServiceImpl implements DownstreamCallService {
    private final DownstreamHttpPort downstreamHttpPort;

    public DownstreamCallServiceImpl(DownstreamHttpPort downstreamHttpPort) {
        this.downstreamHttpPort = downstreamHttpPort;
    }

    @Override
    public ToolCallOutcome call(long sourceId, BoundHttpRequest request, Map<String, Object> options) {
        return ToolCallOutcome.fromDownstream(downstreamHttpPort.send(sourceId, request, options));
    }
}
