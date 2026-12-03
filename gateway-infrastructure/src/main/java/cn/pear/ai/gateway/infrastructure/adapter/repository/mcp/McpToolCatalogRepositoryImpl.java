package cn.pear.ai.gateway.infrastructure.adapter.repository.mcp;

import cn.pear.ai.gateway.domain.mcp.adapter.repository.McpToolCatalogRepository;
import cn.pear.ai.gateway.domain.mcp.model.valobj.CatalogEndpoint;
import cn.pear.ai.gateway.domain.mcp.model.valobj.CatalogEndpointDetail;
import cn.pear.ai.gateway.domain.mcp.model.valobj.EndpointSearch;
import cn.pear.ai.gateway.domain.protocol.adapter.port.OpenApiDocumentReader;
import cn.pear.ai.gateway.infrastructure.dao.PublicationJson;
import cn.pear.ai.gateway.infrastructure.dao.mapper.mcp.McpToolCatalogMapper;
import cn.pear.ai.gateway.infrastructure.dao.mapper.protocol.RequestBindingMapper;
import cn.pear.ai.gateway.infrastructure.dao.projection.mcp.CatalogDocumentRow;
import cn.pear.ai.gateway.infrastructure.dao.projection.mcp.CatalogTargetRow;
import cn.pear.ai.gateway.infrastructure.dao.projection.mcp.ToolExecutionRow;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * 在同一快照中按来源和目标限定可见操作，详情单独读取绑定与规范原文。
 *
 * @author LTWind
 * @date 2026/12/01
 */
@Repository
@RequiredArgsConstructor
@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
public class McpToolCatalogRepositoryImpl implements McpToolCatalogRepository {
    private final McpToolCatalogMapper mcpToolCatalogMapper;
    private final RequestBindingMapper requestBindingMapper;
    private final PublicationJson publicationJson;
    private final OpenApiDocumentReader openApiDocumentReader;

    @Override
    public List<String> sources(String gateway) {
        List<CatalogTargetRow> targets = mcpToolCatalogMapper.activeTargets(gateway, null);
        if (targets.isEmpty()) {
            return List.of();
        }
        Set<Long> published = mcpToolCatalogMapper.publishedSourceIds(gateway, targets);
        return targets.stream().filter(target -> published.contains(target.sourceId()))
                .map(CatalogTargetRow::source).distinct().toList();
    }

    @Override
    public List<CatalogEndpoint> search(String gateway, EndpointSearch search) {
        List<CatalogTargetRow> targets = mcpToolCatalogMapper.activeTargets(gateway, search.source());
        if (targets.isEmpty()) {
            return List.of();
        }
        Map<Long, String> sources = new HashMap<>();
        targets.forEach(target -> sources.put(target.sourceId(), target.source()));
        String keyword = search.keyword();
        String pattern = keyword == null ? null
                : "%" + keyword.replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";
        return mcpToolCatalogMapper.search(gateway, targets, search, pattern, search.limit() + 1).stream()
                .map(row -> new CatalogEndpoint(row.toolId(), sources.get(row.sourceId()), row.method(),
                        row.path(), row.description())).toList();
    }

    @Override
    public Optional<CatalogEndpointDetail> detail(String gateway, long endpointId) {
        ToolExecutionRow row = mcpToolCatalogMapper.publishedEndpoint(gateway, endpointId);
        if (row == null) {
            return Optional.empty();
        }
        CatalogDocumentRow document = mcpToolCatalogMapper.document(gateway, row.sourceId(), row.targetId());
        if (document == null) {
            return Optional.empty();
        }
        CatalogEndpoint endpoint = new CatalogEndpoint(endpointId, document.source(), row.method(), row.path(),
                row.description());
        return Optional.of(new CatalogEndpointDetail(endpoint, publicationJson.object(row.inputSchema()),
                publicationJson.bindings(requestBindingMapper.bindings(row.operationId())),
                openApiDocumentReader.responseSummary(document.document(), row.method(), row.path())));
    }
}
