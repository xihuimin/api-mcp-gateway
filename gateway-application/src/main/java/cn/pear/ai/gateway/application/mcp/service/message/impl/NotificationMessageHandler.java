package cn.pear.ai.gateway.application.mcp.service.message.impl;

import cn.pear.ai.gateway.application.mcp.command.McpMessageCommand;
import cn.pear.ai.gateway.application.mcp.constant.McpMethodEnum;
import cn.pear.ai.gateway.application.mcp.service.message.McpMessageHandler;
import cn.pear.ai.gateway.domain.mcp.model.valobj.McpMessageResponse;

import org.springframework.stereotype.Service;
import java.net.HttpURLConnection;

/**
 * 接收 notifications/initialized 握手确认，并按是否携带请求 id 返回协议响应。
 *
 * @author LTWind
 * @date 2026/12/2
 */
@Service
public class NotificationMessageHandler implements McpMessageHandler {

    @Override
    public McpMethodEnum method() {
        return McpMethodEnum.NOTIFICATIONS_INITIALIZED;
    }

    @Override
    public boolean acceptsNotifications() {
        return true;
    }

    @Override
    public McpMessageResponse handle(McpMessageCommand command) {
        Object id = command.message().id();
        // 握手确认只支持通知形式。客户端携带 id 时，按未知请求回复并回显原 id。
        if (id != null) {
            return McpMessageResponse.reply(McpMessageResponse.errorReply(id, -32601, "Method not found"));
        }
        return McpMessageResponse.empty(HttpURLConnection.HTTP_ACCEPTED);
    }
}
