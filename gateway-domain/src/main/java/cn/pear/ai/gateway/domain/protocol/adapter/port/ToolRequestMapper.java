package cn.pear.ai.gateway.domain.protocol.adapter.port;

import cn.pear.ai.gateway.domain.protocol.model.valobj.ToolRequestDefinition;
import cn.pear.ai.gateway.domain.support.model.valobj.BoundHttpRequest;

import java.util.Map;

/**
 * 使用发布时的 Schema 校验实参，并将实参绑定到下游请求。
 *
 * @author LTWind
 * @date 2026/12/01
 */
public interface ToolRequestMapper {
    /** 校验实参并按发布定义构造 HTTP 请求，参数无效时抛出 IllegalArgumentException。 */
    BoundHttpRequest bind(ToolRequestDefinition tool, Map<String, Object> arguments);
}
