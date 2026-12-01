package cn.pear.ai.gateway.domain.mcp.adapter.repository;

import cn.pear.ai.gateway.domain.mcp.model.valobj.ToolDescription;
import cn.pear.ai.gateway.domain.mcp.model.valobj.ToolExecution;

import java.util.List;
import java.util.Optional;

public interface McpToolCatalog {
    List<ToolDescription> list(String gateway);

    Optional<ToolExecution> findExecution(String gateway, String name);
}
