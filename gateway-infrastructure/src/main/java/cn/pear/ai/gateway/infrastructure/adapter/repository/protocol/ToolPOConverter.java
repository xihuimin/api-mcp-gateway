package cn.pear.ai.gateway.infrastructure.adapter.repository.protocol;

import cn.pear.ai.gateway.domain.protocol.model.valobj.ToolBinding;
import cn.pear.ai.gateway.domain.protocol.model.valobj.ToolDefinition;
import cn.pear.ai.gateway.infrastructure.dao.PublicationJson;
import cn.pear.ai.gateway.infrastructure.dao.po.protocol.GatewayToolPO;
import cn.pear.ai.gateway.infrastructure.dao.po.protocol.OperationTagPO;
import cn.pear.ai.gateway.infrastructure.dao.po.protocol.RequestBindingPO;
import cn.pear.ai.gateway.infrastructure.dao.po.protocol.SourceOperationPO;

import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.IntStream;

@Component
public class ToolPOConverter {
    private final PublicationJson publicationJson;

    public ToolPOConverter(PublicationJson publicationJson) {
        this.publicationJson = publicationJson;
    }

    public SourceOperationPO operation(
            long sourceId, long targetId, long operationId, ToolDefinition tool) {
        return SourceOperationPO.builder()
                .operationId(operationId)
                .sourceId(sourceId)
                .targetId(targetId)
                .httpMethod(tool.request().method())
                .pathTemplate(tool.request().path())
                .callOptions(
                        tool.request().callOptions().isEmpty()
                                ? null
                                : publicationJson.json(tool.request().callOptions()))
                .build();
    }

    public GatewayToolPO publishedTool(String gateway, long operationId, ToolDefinition tool) {
        return GatewayToolPO.builder()
                .gatewayId(gateway)
                .operationId(operationId)
                .toolName(tool.name())
                .toolDescription(tool.description())
                .inputSchema(publicationJson.json(tool.request().inputSchema()))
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
                                        .serialization(publicationJson.serialization(binding.serialization()))
                                        .build())
                .toList();
    }
}
