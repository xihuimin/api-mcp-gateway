package cn.pear.ai.gateway.domain.protocol.service;

import cn.pear.ai.gateway.domain.protocol.model.valobj.ToolExecution;
import cn.pear.ai.gateway.domain.protocol.model.valobj.ToolRequestDefinition;
import cn.pear.ai.gateway.domain.support.model.valobj.BoundHttpRequest;

import java.util.Map;
import java.util.Optional;

/**
 * 读取可执行的工具定义，按发布时的 Schema 和绑定规则构造下游请求。
 *
 * @author LTWind
 * @date 2026/12/02
 */
public interface ToolBindingService {
    /** 按授权网关与端点 ID读取当前可执行的定义，读取完成即结束快照事务。 */
    Optional<ToolExecution> findExecution(String gateway, long endpointId);

    /** 使用已发布的 Schema 校验参数，并按绑定规则构造下游请求。 */
    BoundHttpRequest bind(ToolRequestDefinition definition, Map<String, Object> arguments);
}
