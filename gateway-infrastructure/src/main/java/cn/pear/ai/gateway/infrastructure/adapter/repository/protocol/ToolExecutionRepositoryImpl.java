package cn.pear.ai.gateway.infrastructure.adapter.repository.protocol;

import cn.pear.ai.gateway.domain.protocol.adapter.repository.ToolExecutionRepository;
import cn.pear.ai.gateway.domain.protocol.model.valobj.ToolBinding;
import cn.pear.ai.gateway.domain.protocol.model.valobj.ToolExecution;
import cn.pear.ai.gateway.domain.protocol.model.valobj.ToolRequestDefinition;
import cn.pear.ai.gateway.infrastructure.dao.PublicationJson;
import cn.pear.ai.gateway.infrastructure.dao.mapper.mcp.McpToolCatalogMapper;
import cn.pear.ai.gateway.infrastructure.dao.mapper.protocol.RequestBindingMapper;
import cn.pear.ai.gateway.infrastructure.dao.projection.mcp.ExecutionTargetRow;
import cn.pear.ai.gateway.infrastructure.dao.projection.mcp.ToolExecutionRow;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 在同一读事务内从发布定义和参数绑定组装执行快照。
 *
 * @author LTWind
 * @date 2026/12/01
 */
@Repository
@RequiredArgsConstructor
@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
public class ToolExecutionRepositoryImpl implements ToolExecutionRepository {
    private final McpToolCatalogMapper mcpToolCatalogMapper;
    private final RequestBindingMapper requestBindingMapper;
    private final PublicationJson publicationJson;

    @Override
    public Optional<ToolExecution> findExecution(String gateway, long endpointId) {
        ToolExecutionRow endpoint = mcpToolCatalogMapper.publishedEndpoint(gateway, endpointId);
        if (endpoint == null) {
            return Optional.empty();
        }
        ExecutionTargetRow target = mcpToolCatalogMapper.executionTarget(
                gateway, endpoint.sourceId(), endpoint.targetId());
        if (target == null) {
            return Optional.empty();
        }
        List<ToolBinding> bindings = publicationJson.bindings(requestBindingMapper.bindings(endpoint.operationId()));
        Map<String, Object> options = new HashMap<>(publicationJson.object(target.defaults()));
        options.putAll(publicationJson.object(endpoint.overrides()));
        ToolRequestDefinition tool = new ToolRequestDefinition(endpoint.method(), endpoint.path(), target.baseUrl(),
                publicationJson.object(endpoint.inputSchema()), bindings, options);
        return Optional.of(new ToolExecution(endpoint.toolId(), endpoint.toolName(), endpoint.sourceId(), tool));
    }
}
