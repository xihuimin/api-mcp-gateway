package cn.pear.ai.gateway.application.mcp.service.message.impl;

import cn.pear.ai.gateway.application.mcp.command.McpMessageCommand;
import cn.pear.ai.gateway.application.mcp.constant.McpMethodEnum;
import cn.pear.ai.gateway.application.mcp.service.message.McpMessageHandler;
import cn.pear.ai.gateway.domain.mcp.model.valobj.GenericMcpTools;
import cn.pear.ai.gateway.domain.mcp.model.valobj.McpMessageResponse;
import org.springframework.stereotype.Service;

import java.util.Map;

/**
 * 处理 tools/list，返回已授权网关共用的两个固定入口。
 *
 * @author LTWind
 * @date 2026/12/2
 */
@Service
public class ToolsListMessageHandler implements McpMessageHandler {

    @Override
    public McpMethodEnum method() {
        return McpMethodEnum.LIST_TOOLS;
    }

    @Override
    public McpMessageResponse handle(McpMessageCommand command) {
        return McpMessageResponse.reply(
                McpMessageResponse.resultReply(command.message().id(), Map.of("tools", GenericMcpTools.TOOLS)));
    }
}
