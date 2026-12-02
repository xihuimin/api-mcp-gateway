package cn.pear.ai.gateway.infrastructure.adapter.repository.mcp;

import cn.pear.ai.gateway.domain.mcp.adapter.repository.McpToolCatalogRepository;
import cn.pear.ai.gateway.domain.mcp.model.valobj.ToolDescription;
import cn.pear.ai.gateway.infrastructure.dao.PublicationJson;
import cn.pear.ai.gateway.infrastructure.dao.mapper.mcp.McpToolCatalogMapper;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 从发布表读取当前可发现工具的描述与输入 Schema。
 *
 * @author LTWind
 * @date 2026/12/01
 */
@Repository
@RequiredArgsConstructor
public class McpToolCatalogRepositoryImpl implements McpToolCatalogRepository {
    private final McpToolCatalogMapper mcpToolCatalogMapper;
    private final PublicationJson publicationJson;

    /**
     * 将目录行中的有效描述和已发布的输入 Schema 还原为客户端工具描述。
     *
     * @param gateway 本次请求已获授权的网关标识
     * @return 按发布名排序的可用工具描述
     * @throws IllegalStateException 持久化的输入 Schema 无法读取为 JSON 对象时抛出
     */
    @Override
    public List<ToolDescription> list(String gateway) {
        return mcpToolCatalogMapper.list(gateway).stream()
                .map(row -> new ToolDescription(row.name(), row.description(), publicationJson.object(row.inputSchema())))
                .toList();
    }
}
