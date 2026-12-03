package cn.pear.ai.gateway.domain.mcp.model.valobj;

/**
 * 已发布端点在目录中的公开摘要。
 *
 * @author LTWind
 * @date 2026/12/03
 */
public record CatalogEndpoint(long id, String source, String method, String path, String description) {}
