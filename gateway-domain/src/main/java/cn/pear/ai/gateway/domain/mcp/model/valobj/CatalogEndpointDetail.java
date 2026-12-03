package cn.pear.ai.gateway.domain.mcp.model.valobj;

import cn.pear.ai.gateway.domain.protocol.model.valobj.ToolBinding;

import java.util.List;
import java.util.Map;

/**
 * 同一发布快照内的端点摘要、输入定义、请求绑定和规范响应摘要。
 *
 * @author LTWind
 * @date 2026/12/03
 */
public record CatalogEndpointDetail(CatalogEndpoint endpoint, Map<String, Object> inputSchema,
        List<ToolBinding> bindings, Map<String, Object> responses) {}
