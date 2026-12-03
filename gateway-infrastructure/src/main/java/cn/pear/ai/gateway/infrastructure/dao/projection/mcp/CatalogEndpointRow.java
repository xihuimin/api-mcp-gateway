package cn.pear.ai.gateway.infrastructure.dao.projection.mcp;

/**
 * 搜索结果仅携带端点摘要，来源代码从同一读事务的目标范围取得。
 *
 * @author LTWind
 * @date 2026/12/03
 */
public record CatalogEndpointRow(long toolId, long sourceId, String method, String path, String description) {}
