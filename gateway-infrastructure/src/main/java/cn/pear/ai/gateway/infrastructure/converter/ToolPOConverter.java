package cn.pear.ai.gateway.infrastructure.converter;

import cn.pear.ai.gateway.domain.model.tool.Tool;
import cn.pear.ai.gateway.domain.model.tool.ToolBinding;
import cn.pear.ai.gateway.domain.model.tool.ToolBindingLocationEnum;
import cn.pear.ai.gateway.domain.model.tool.ToolExecution;
import cn.pear.ai.gateway.infrastructure.persistence.po.GatewayToolPO;
import cn.pear.ai.gateway.infrastructure.persistence.po.OperationTagPO;
import cn.pear.ai.gateway.infrastructure.persistence.po.RequestBindingPO;
import cn.pear.ai.gateway.infrastructure.persistence.po.SourceOperationPO;
import cn.pear.ai.gateway.infrastructure.persistence.projection.ToolExecutionRow;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.IntStream;

/**
 * 将发布定义转换为操作、工具、标签和绑定记录，从联查结果还原调用配置。
 *
 * @author LTWind
 * @date 2026/11/20
 */
@Component
public class ToolPOConverter {
    private final ObjectMapper objectMapper;

    public ToolPOConverter(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public SourceOperationPO operation(long sourceId, long targetId, long operationId, Tool tool) {
        return SourceOperationPO.builder()
                .operationId(operationId)
                .sourceId(sourceId)
                .targetId(targetId)
                .httpMethod(tool.method())
                .pathTemplate(tool.path())
                .callOptions(tool.callOptions().isEmpty() ? null : json(tool.callOptions()))
                .build();
    }

    public GatewayToolPO publishedTool(String gateway, long operationId, Tool tool) {
        return GatewayToolPO.builder()
                .gatewayId(gateway)
                .operationId(operationId)
                .toolName(tool.name())
                .toolDescription(tool.description())
                .inputSchema(json(tool.inputSchema()))
                .build();
    }

    public List<OperationTagPO> tags(long operationId, List<String> names) {
        return IntStream.range(0, names.size())
                .mapToObj(
                        index ->
                                OperationTagPO.builder()
                                        .operationId(operationId)
                                        .position(index)
                                        .tagName(names.get(index))
                                        .build())
                .toList();
    }

    public List<RequestBindingPO> bindings(long operationId, List<ToolBinding> bindings) {
        // 绑定按 operationId 归属操作，数组参数的 style 和 explode 存入 serialization。
        return bindings.stream()
                .map(
                        binding ->
                                RequestBindingPO.builder()
                                        .operationId(operationId)
                                        .argumentPath(binding.argumentPath())
                                        .location(binding.location().name())
                                        .destination(binding.destination())
                                        .serialization(binding.serialization())
                                        .build())
                .toList();
    }

    public Optional<ToolExecution> execution(List<ToolExecutionRow> rows) {
        if (rows.isEmpty()) {
            return Optional.empty();
        }
        // 联查结果每个绑定占一行，重复出现的工具、输入 Schema 和 HTTP 目标从首行取出即可。
        ToolExecutionRow first = rows.get(0);
        // 跳过左连接产生的空绑定行。其余行保留 serialization，供下游按发布配置拼接查询数组。
        var bindings =
                rows.stream()
                        .filter(row -> row.argumentPath() != null)
                        .map(
                                row ->
                                        new ToolBinding(
                                                row.argumentPath(),
                                                storedLocation(row.location()),
                                                row.destination(),
                                                row.serialization()))
                        .toList();
        // 先取 HTTP 目标的默认选项，再以操作级选项覆盖同名配置。
        var options = new HashMap<>(object(first.defaults()));
        options.putAll(object(first.overrides()));
        Tool tool =
                new Tool(
                        first.name(),
                        first.description(),
                        first.method(),
                        first.path(),
                        first.baseUrl(),
                        object(first.inputSchema()),
                        List.of(),
                        bindings,
                        options);
        return Optional.of(new ToolExecution(first.toolId(), first.sourceId(), tool));
    }

    private static ToolBindingLocationEnum storedLocation(String location) {
        try {
            return ToolBindingLocationEnum.valueOf(location);
        } catch (IllegalArgumentException invalidLocation) {
            throw new IllegalStateException("Unsupported stored binding", invalidLocation);
        }
    }

    public String json(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Could not encode publication", e);
        }
    }

    public Map<String, Object> object(String value) {
        try {
            return value == null ? Map.of() : objectMapper.readValue(value, new TypeReference<>() {});
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Invalid stored publication", e);
        }
    }
}
