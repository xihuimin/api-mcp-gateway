package cn.pear.ai.gateway.application.mcp.service.impl;

import cn.pear.ai.gateway.application.mcp.service.McpToolCatalogAppService;
import cn.pear.ai.gateway.domain.mcp.adapter.repository.McpToolCatalog;
import cn.pear.ai.gateway.domain.mcp.model.valobj.ToolExecution;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Service
public class McpToolCatalogAppServiceImpl implements McpToolCatalogAppService {
    private final McpToolCatalog mcpToolCatalog;

    public McpToolCatalogAppServiceImpl(McpToolCatalog mcpToolCatalog) {
        this.mcpToolCatalog = mcpToolCatalog;
    }

    @Transactional(
            readOnly = true,
            propagation = Propagation.REQUIRES_NEW,
            isolation = Isolation.REPEATABLE_READ)
    public Optional<ToolExecution> findExecution(String gateway, String name) {
        return mcpToolCatalog.findExecution(gateway, name);
    }
}
