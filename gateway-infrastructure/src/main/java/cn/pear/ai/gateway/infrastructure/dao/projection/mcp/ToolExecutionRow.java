package cn.pear.ai.gateway.infrastructure.dao.projection.mcp;

/**
 * 工具执行快照的一行联查结果。同一工具有多个请求绑定时，每行重复工具和目标字段。
 *
 * @param toolId 已发布工具的业务标识
 * @param sourceId 操作所属的规范来源标识
 * @param inputSchema 校验 MCP 实参所用的已发布 JSON Schema 文本
 * @param method 下游操作的 HTTP 方法
 * @param path 下游操作的路径模板
 * @param baseUrl 当前操作绑定的下游目标基础地址
 * @param defaults 下游目标的默认调用选项 JSON，可为空
 * @param overrides 操作级调用选项 JSON，可为空，存在时覆盖同名默认选项
 * @param argumentPath 指向 MCP 实参的 JSON Pointer，无请求绑定时为空
 * @param location 实参写入下游请求的位置，如 {@code PATH} 或 {@code BODY}，无绑定时为空
 * @param destination 在下游请求中使用的参数名，正文绑定使用空字符串，无绑定时为空
 * @param serialization 发布时保存的序列化元数据 JSON，例如查询数组的编码方式，可为空
 *
 * @author LTWind
 * @date 2026/11/20
 */
public record ToolExecutionRow(
        long toolId,
        long sourceId,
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
