package cn.pear.ai.gateway.infrastructure.dao.projection.protocol;

/**
 * 按来源汇总当前工具数。
 *
 * @author LTWind
 * @date 2026/11/21
 */
public record SourceSummaryRow(String code, String name, int status, int version, long toolCount) {}
