package cn.pear.ai.gateway.domain.protocol.model.valobj;

/**
 * 来源状态、版本及当前操作的工具数。
 *
 * @author LTWind
 * @date 2026/11/21
 */
public record SourceSummary(String code, String name, int status, int version, long toolCount) {}
