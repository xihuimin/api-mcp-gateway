package cn.pear.ai.gateway.infrastructure.dao.mapper.mcp;

import cn.pear.ai.gateway.domain.mcp.model.valobj.EndpointSearch;
import cn.pear.ai.gateway.infrastructure.dao.projection.mcp.CatalogDocumentRow;
import cn.pear.ai.gateway.infrastructure.dao.projection.mcp.CatalogEndpointRow;
import cn.pear.ai.gateway.infrastructure.dao.projection.mcp.CatalogTargetRow;
import cn.pear.ai.gateway.infrastructure.dao.projection.mcp.ExecutionTargetRow;
import cn.pear.ai.gateway.infrastructure.dao.projection.mcp.ToolExecutionRow;

import java.util.List;
import java.util.Set;

/**
 * 目录和执行共用发布状态、来源及目标归属条件。多次读取由仓储的读事务覆盖。
 *
 * @author LTWind
 * @date 2026/12/01
 */
public interface McpToolCatalogMapper {
    List<CatalogTargetRow> activeTargets(String gateway, String source);

    Set<Long> publishedSourceIds(String gateway, List<CatalogTargetRow> targets);

    List<CatalogEndpointRow> search(String gateway, List<CatalogTargetRow> targets, EndpointSearch search,
            String keywordPattern, int fetchSize);

    ToolExecutionRow publishedEndpoint(String gateway, long endpointId);

    CatalogDocumentRow document(String gateway, long sourceId, long targetId);

    ExecutionTargetRow executionTarget(String gateway, long sourceId, long targetId);
}
