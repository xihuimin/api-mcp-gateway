package cn.pear.ai.gateway.infrastructure.dao.mapper.mcp;

import cn.pear.ai.gateway.infrastructure.dao.projection.mcp.ToolDescriptionRow;
import cn.pear.ai.gateway.infrastructure.dao.projection.mcp.ToolExecutionRow;

import java.util.List;

public interface McpToolCatalogMapper {
    List<ToolDescriptionRow> list(String gateway);

    List<ToolExecutionRow> find(String gateway, String name);
}
