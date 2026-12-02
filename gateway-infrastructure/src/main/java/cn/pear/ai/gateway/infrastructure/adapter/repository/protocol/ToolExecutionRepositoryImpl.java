package cn.pear.ai.gateway.infrastructure.adapter.repository.protocol;

import cn.pear.ai.gateway.domain.protocol.adapter.repository.ToolExecutionRepository;
import cn.pear.ai.gateway.domain.protocol.model.valobj.ToolBinding;
import cn.pear.ai.gateway.domain.protocol.model.valobj.ToolBindingLocationEnum;
import cn.pear.ai.gateway.domain.protocol.model.valobj.ToolExecution;
import cn.pear.ai.gateway.domain.protocol.model.valobj.ToolRequestDefinition;
import cn.pear.ai.gateway.infrastructure.dao.PublicationJson;
import cn.pear.ai.gateway.infrastructure.dao.mapper.mcp.McpToolCatalogMapper;
import cn.pear.ai.gateway.infrastructure.dao.projection.mcp.ToolExecutionRow;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 在同一读事务内从发布定义和参数绑定组装执行快照。
 *
 * @author LTWind
 * @date 2026/12/01
 */
@Repository
@RequiredArgsConstructor
public class ToolExecutionRepositoryImpl implements ToolExecutionRepository {
    private final McpToolCatalogMapper mcpToolCatalogMapper;
    private final PublicationJson publicationJson;

    /**
     * 按绑定记录顺序组装工具快照，操作级调用选项覆盖目标的同名默认选项。
     *
     * @param gateway 本次请求已获授权的网关标识
     * @param name 客户端使用的工具发布名
     * @return 含目标与绑定的执行快照，无绑定的工具保留空绑定列表，工具不可用时返回空
     * @throws IllegalStateException 持久化的 Schema、调用选项或绑定位置无法还原时抛出
     */
    @Override
    @Transactional(readOnly = true, propagation = Propagation.REQUIRES_NEW, isolation = Isolation.REPEATABLE_READ)
    public Optional<ToolExecution> findExecution(String gateway, String name) {
        List<ToolExecutionRow> rows = mcpToolCatalogMapper.findExecution(gateway, name);
        if (rows.isEmpty()) {
            return Optional.empty();
        }
        // 联查结果每个绑定占一行，重复出现的工具、输入 Schema 和 HTTP 目标从首行取出即可。
        ToolExecutionRow first = rows.get(0);
        // 跳过左连接产生的空绑定行。其余行保留 serialization，供下游按发布配置拼接查询数组。
        List<ToolBinding> bindings =
                rows.stream()
                        .filter(row -> row.argumentPath() != null)
                        .map(
                                row ->
                                        new ToolBinding(
                                                row.argumentPath(),
                                                storedLocation(row.location()),
                                                row.destination(),
                                                publicationJson.binding(row.serialization())))
                        .toList();
        // 先取 HTTP 目标的默认选项，再以操作级选项覆盖同名配置。
        Map<String, Object> options = new HashMap<>(publicationJson.object(first.defaults()));
        options.putAll(publicationJson.object(first.overrides()));
        ToolRequestDefinition tool =
                new ToolRequestDefinition(
                        first.method(),
                        first.path(),
                        first.baseUrl(),
                        publicationJson.object(first.inputSchema()),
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
}
