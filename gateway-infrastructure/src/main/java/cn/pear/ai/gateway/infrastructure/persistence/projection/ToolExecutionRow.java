package cn.pear.ai.gateway.infrastructure.persistence.projection;

/**
 * 单次调用从同一读快照取得的工具与目标。
 *
 * @author LTWind
 * @date 2026/11/20
 */
public record ToolExecutionRow(
        long toolId,
        long sourceId,
        String name,
        String description,
        String inputSchema,
        String method,
        String path,
        String baseUrl,
        String defaults,
        String overrides,
        String argumentPath,
        String location,
        String destination,
        String serialization) {}
