package cn.pear.ai.gateway.domain.protocol.model.valobj;

import java.util.Set;

/**
 * 稳定工具标识及本次读取的完整调用配置。
 *
 * @param toolName 实际业务端点的发布名，供执行审计使用
 * @param sourceId 工具所属规范的稳定来源 ID，用于隔离下游故障
 * @author LTWind
 * @date 2026/11/21
 */
public record ToolExecution(long toolId, String toolName, long sourceId, ToolRequestDefinition tool) {
    /** 应在调用审计中遮蔽的头部和 Cookie 参数。 */
    public Set<String> sensitiveArguments() {
        return ToolBinding.sensitiveArguments(tool.bindings());
    }

    @Override
    public String toString() {
        return "ToolExecution[toolId=" + toolId + ", sourceId=" + sourceId + "]";
    }
}
