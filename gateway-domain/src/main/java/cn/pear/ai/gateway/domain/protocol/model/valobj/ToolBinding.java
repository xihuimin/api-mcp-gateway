package cn.pear.ai.gateway.domain.protocol.model.valobj;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 从 MCP 参数 JSON Pointer 到下游请求位置的映射。
 *
 * @param argumentPath 工具输入中的 JSON Pointer
 * @param location 下游请求中的绑定位置
 * @param destination 该位置对应的参数名
 * @param serialization 导入时保存的序列化元数据，可为空
 *
 * @author LTWind
 * @date 2026/11/21
 */
public record ToolBinding(
        String argumentPath, ToolBindingLocationEnum location, String destination, BindingSerialization serialization) {
    public ToolBinding {
        if (serialization == null) serialization = BindingSerialization.DEFAULT;
    }

    /**
     * 取得审计记录中需遮蔽的请求头和 Cookie 参数名。
     *
     * @param bindings 本次执行快照的参数绑定
     * @return 解码 JSON Pointer 后的顶层参数名
     */
    public static Set<String> sensitiveArguments(List<ToolBinding> bindings) {
        return bindings.stream()
                .filter(binding -> binding.location() == ToolBindingLocationEnum.HEADER
                        || binding.location() == ToolBindingLocationEnum.COOKIE)
                .map(binding -> binding.argumentPath().substring(1).replace("~1", "/").replace("~0", "~"))
                .collect(Collectors.toUnmodifiableSet());
    }
}
