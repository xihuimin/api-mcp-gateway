package cn.pear.ai.gateway.application.mcp.service.message;

import cn.pear.ai.gateway.application.mcp.command.McpMessageCommand;
import cn.pear.ai.gateway.application.mcp.constant.McpMethodEnum;
import cn.pear.ai.gateway.domain.mcp.model.valobj.McpMessageResponse;

/**
 * MCP 消息处理接口。
 *
 * @author LTWind
 * @date 2026/12/02
 */
public interface McpMessageHandler {

    /** 声明该处理器接收的 MCP 方法，供消息入口建立分发表。 */
    McpMethodEnum method();

    /** 普通请求处理器只执行带 id 的请求，接收通知的处理器显式覆盖此方法。 */
    default boolean acceptsNotifications() {
        return false;
    }

    /** 执行已完成入口校验的消息，并生成可直接写出的响应。 */
    McpMessageResponse handle(McpMessageCommand command);
}
