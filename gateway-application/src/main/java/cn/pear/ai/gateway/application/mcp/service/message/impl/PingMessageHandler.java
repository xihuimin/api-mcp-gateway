package cn.pear.ai.gateway.application.mcp.service.message.impl;

import cn.pear.ai.gateway.application.mcp.command.McpMessageCommand;
import cn.pear.ai.gateway.application.mcp.constant.McpMethodEnum;
import cn.pear.ai.gateway.application.mcp.service.message.McpMessageHandler;
import cn.pear.ai.gateway.domain.mcp.model.valobj.McpMessageResponse;

import org.springframework.stereotype.Service;

import java.util.Map;

/**
 * 处理 ping，回显请求标识并返回空的结果对象。
 *
 * @author LTWind
 * @date 2026/12/2
 */
@Service
public class PingMessageHandler implements McpMessageHandler {

    @Override
    public McpMethodEnum method() {
        return McpMethodEnum.PING;
    }

    @Override
    public McpMessageResponse handle(McpMessageCommand command) {
        return McpMessageResponse.reply(McpMessageResponse.resultReply(command.message().id(), Map.of()));
    }
}
