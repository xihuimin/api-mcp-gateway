package cn.pear.ai.gateway.application.mcp.service.impl;

import cn.pear.ai.gateway.application.mcp.service.McpEndpointReadAppService;
import cn.pear.ai.gateway.domain.access.service.ApiKeyAuthorizationService;
import cn.pear.ai.gateway.domain.mcp.adapter.repository.McpToolCatalogRepository;
import cn.pear.ai.gateway.domain.mcp.model.valobj.CatalogEndpoint;
import cn.pear.ai.gateway.domain.mcp.model.valobj.CatalogEndpointDetail;
import cn.pear.ai.gateway.domain.mcp.model.valobj.EndpointSearch;
import cn.pear.ai.gateway.domain.mcp.model.valobj.McpClientIdentity;
import cn.pear.ai.gateway.domain.protocol.model.valobj.ToolExecution;
import cn.pear.ai.gateway.domain.protocol.service.ToolBindingService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

/**
 * 每次查询创建独立的只读快照；授权、发布状态和绑定在同一时点生效。
 *
 * @author LTWind
 * @date 2026/12/03
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true, propagation = Propagation.REQUIRES_NEW, isolation = Isolation.REPEATABLE_READ)
public class McpEndpointReadAppServiceImpl implements McpEndpointReadAppService {
    private final ApiKeyAuthorizationService apiKeyAuthorizationService;
    private final McpToolCatalogRepository mcpToolCatalogRepository;
    private final ToolBindingService toolBindingService;

    @Override
    public List<String> listSources(McpClientIdentity client) {
        return mcpToolCatalogRepository.sources(authorizedGateway(client));
    }

    @Override
    public List<CatalogEndpoint> search(McpClientIdentity client, EndpointSearch search) {
        return mcpToolCatalogRepository.search(authorizedGateway(client), search);
    }

    @Override
    public Optional<CatalogEndpointDetail> getDetail(McpClientIdentity client, long endpointId) {
        return mcpToolCatalogRepository.detail(authorizedGateway(client), endpointId);
    }

    @Override
    public Optional<ToolExecution> getExecution(McpClientIdentity client, long endpointId) {
        return toolBindingService.findExecution(authorizedGateway(client), endpointId);
    }

    private String authorizedGateway(McpClientIdentity client) {
        apiKeyAuthorizationService.requireCurrentGrant(client.userId(), client.keyId(), client.gateway());
        return client.gateway();
    }
}
