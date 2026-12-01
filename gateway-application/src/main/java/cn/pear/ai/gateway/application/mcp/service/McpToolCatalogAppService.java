package cn.pear.ai.gateway.application.mcp.service;

import cn.pear.ai.gateway.domain.mcp.model.valobj.ToolExecution;

import java.util.Optional;

public interface McpToolCatalogAppService {
    Optional<ToolExecution> findExecution(String gateway, String name);
}
