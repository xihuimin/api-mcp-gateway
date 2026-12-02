package cn.pear.ai.gateway.domain.mcp.service;

import cn.pear.ai.gateway.domain.mcp.model.valobj.McpCallResult;
import cn.pear.ai.gateway.domain.mcp.model.valobj.McpTool;

import java.util.List;

/**
 * 管理调试客户端会话及本轮会话可用的工具。
 *
 * @author LTWind
 * @date 2026/12/02
 */
public interface McpClientService {
    /** 握手并打开一个可关闭的客户端会话。 */
    Conversation open(String gateway, String apiKey);

    /** 调试回合持有的 MCP 会话，结束回合时释放会话资源。 */
    interface Conversation extends AutoCloseable {
        /** 查询当前会话可见的工具。 */
        List<McpTool> tools();

        /** 通过当前会话调用工具。 */
        McpCallResult call(String name, String arguments);

        /** 释放该回合打开的远程会话。 */
        @Override
        void close();
    }
}
