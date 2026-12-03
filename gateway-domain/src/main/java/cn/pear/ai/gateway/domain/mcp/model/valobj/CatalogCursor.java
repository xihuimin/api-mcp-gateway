package cn.pear.ai.gateway.domain.mcp.model.valobj;

/**
 * 目录续页的位置及所属网关，游标不承载调用方授权。
 *
 * @author LTWind
 * @date 2026/12/03
 */
public record CatalogCursor(String gateway, EndpointSearch query) {}
