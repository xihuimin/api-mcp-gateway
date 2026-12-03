package cn.pear.ai.gateway.infrastructure.dao.projection.mcp;

/**
 * 当前网关内已启用来源的合法目标，用来源和目标的组合限定端点范围。
 *
 * @author LTWind
 * @date 2026/12/03
 */
public record CatalogTargetRow(long sourceId, long targetId, String source) {}
