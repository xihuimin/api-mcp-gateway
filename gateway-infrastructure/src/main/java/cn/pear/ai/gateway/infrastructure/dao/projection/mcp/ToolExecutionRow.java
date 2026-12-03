package cn.pear.ai.gateway.infrastructure.dao.projection.mcp;

/**
 * 当前发布操作的输入定义及目标标识，来源和目标可用性在同一读事务中核验。
 *
 * @author LTWind
 * @date 2026/12/03
 */
public record ToolExecutionRow(long toolId, String toolName, long operationId, long sourceId, long targetId,
        String method, String path, String description, String inputSchema, String overrides) {}
