package cn.pear.ai.gateway.domain.protocol.model.valobj;

/**
 * 从 MCP 参数 JSON Pointer 到下游请求位置的映射。
 *
 * @param serialization 导入时保存的序列化元数据，可为空
 * @author LTWind
 * @date 2026/11/21
 */
public record ToolBinding(
        String argumentPath,
        ToolBindingLocationEnum location,
        String destination,
        BindingSerialization serialization) {
    public ToolBinding {
        if (serialization == null) serialization = BindingSerialization.DEFAULT;
    }
}
