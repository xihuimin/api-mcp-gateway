package cn.pear.ai.gateway.infrastructure.dao.projection.mcp;

/**
 * 只在查询单个可用端点的详情时读取来源原文。
 *
 * @author LTWind
 * @date 2026/12/03
 */
public record CatalogDocumentRow(String source, byte[] document) {}
