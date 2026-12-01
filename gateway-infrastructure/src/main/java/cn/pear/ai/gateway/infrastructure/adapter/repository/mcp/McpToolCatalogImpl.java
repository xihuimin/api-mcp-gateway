package cn.pear.ai.gateway.infrastructure.adapter.repository.mcp;

import cn.pear.ai.gateway.domain.mcp.adapter.repository.McpToolCatalog;
import cn.pear.ai.gateway.domain.mcp.model.valobj.ToolDescription;
import cn.pear.ai.gateway.domain.mcp.model.valobj.ToolExecution;
import cn.pear.ai.gateway.domain.protocol.model.valobj.ToolBinding;
import cn.pear.ai.gateway.domain.protocol.model.valobj.ToolBindingLocationEnum;
import cn.pear.ai.gateway.domain.protocol.model.valobj.ToolRequestDefinition;
import cn.pear.ai.gateway.infrastructure.dao.PublicationJson;
import cn.pear.ai.gateway.infrastructure.dao.mapper.mcp.McpToolCatalogMapper;
import cn.pear.ai.gateway.infrastructure.dao.projection.mcp.ToolExecutionRow;

import org.springframework.stereotype.Repository;

import java.util.HashMap;
import java.util.List;
import java.util.Optional;

@Repository
public class McpToolCatalogImpl implements McpToolCatalog {
    private final McpToolCatalogMapper mapper;
    private final PublicationJson json;

    public McpToolCatalogImpl(McpToolCatalogMapper mapper, PublicationJson json) {
        this.mapper = mapper;
        this.json = json;
    }

    @Override
    public List<ToolDescription> list(String gateway) {
        return mapper.list(gateway).stream()
                .map(
                        row ->
                                new ToolDescription(
                                        row.name(),
                                        row.description(),
                                        json.object(row.inputSchema())))
                .toList();
    }

    public Optional<ToolExecution> findExecution(String gateway, String name) {
        var rows = mapper.find(gateway, name);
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
                                                json.binding(row.serialization())))
                        .toList();
        // 先取 HTTP 目标的默认选项，再以操作级选项覆盖同名配置。
        var options = new HashMap<>(json.object(first.defaults()));
        options.putAll(json.object(first.overrides()));
        var request =
                new ToolRequestDefinition(
                        first.method(),
                        first.path(),
                        first.baseUrl(),
                        json.object(first.inputSchema()),
                        bindings,
                        options);
        return Optional.of(
                new ToolExecution(first.toolId(), first.sourceId(), request));
    }

    private static ToolBindingLocationEnum storedLocation(String location) {
        try {
            return ToolBindingLocationEnum.valueOf(location);
        } catch (IllegalArgumentException invalidLocation) {
            throw new IllegalStateException("Unsupported stored binding", invalidLocation);
        }
    }
}
