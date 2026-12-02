package cn.pear.ai.gateway.application.mcp.service.message.impl;

import cn.pear.ai.gateway.application.mcp.command.McpMessageCommand;
import cn.pear.ai.gateway.application.mcp.constant.McpMethodEnum;
import cn.pear.ai.gateway.application.mcp.service.message.McpMessageHandler;
import cn.pear.ai.gateway.domain.mcp.adapter.repository.McpToolCatalogRepository;
import cn.pear.ai.gateway.domain.mcp.model.valobj.McpMessageResponse;
import cn.pear.ai.gateway.domain.mcp.model.valobj.ToolDescription;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

/**
 * 处理 tools/list，返回当前网关可发现的工具。
 *
 * @author LTWind
 * @date 2026/12/2
 */
@Service
@RequiredArgsConstructor
public class ToolsListMessageHandler implements McpMessageHandler {
    private final McpToolCatalogRepository mcpToolCatalogRepository;


    @Override
    public McpMethodEnum method() {
        return McpMethodEnum.LIST_TOOLS;
    }

    @Override
    public McpMessageResponse handle(McpMessageCommand command) {
        List<ToolDescription> tools = mcpToolCatalogRepository.list(command.client().gateway());
        return McpMessageResponse.reply(McpMessageResponse.resultReply(command.message().id(), Map.of("tools", tools)));
    }
}
