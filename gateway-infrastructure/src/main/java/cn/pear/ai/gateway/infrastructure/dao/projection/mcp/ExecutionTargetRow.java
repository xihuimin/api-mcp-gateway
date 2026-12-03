package cn.pear.ai.gateway.infrastructure.dao.projection.mcp;

/**
 * 通过可用性检查的下游目标与默认调用选项。
 *
 * @author LTWind
 * @date 2026/12/03
 */
public record ExecutionTargetRow(String baseUrl, String defaults) {}
