package cn.pear.ai.gateway.domain.model.tool;

/**
 * 稳定工具标识及本次读取的完整调用配置。
 *
 * @param sourceId 工具所属规范的稳定来源 ID，用于隔离下游故障
 * @author LTWind
 * @date 2026/11/21
 */
public record ToolExecution(long toolId, long sourceId, Tool tool) {}
