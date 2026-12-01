package cn.pear.ai.gateway.domain.support.adapter.port;

import cn.pear.ai.gateway.domain.support.model.valobj.BoundHttpRequest;
import cn.pear.ai.gateway.domain.support.model.valobj.DownstreamResult;

public interface DownstreamHttpPort {
    DownstreamResult send(
            long sourceId, BoundHttpRequest request);
}
