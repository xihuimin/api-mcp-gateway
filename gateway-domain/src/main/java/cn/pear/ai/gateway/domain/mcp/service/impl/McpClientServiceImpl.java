package cn.pear.ai.gateway.domain.mcp.service.impl;

import cn.pear.ai.gateway.domain.mcp.adapter.port.McpSyncClient;
import cn.pear.ai.gateway.domain.mcp.model.valobj.McpCallResult;
import cn.pear.ai.gateway.domain.mcp.model.valobj.McpTool;
import cn.pear.ai.gateway.domain.mcp.service.McpClientService;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 管理调试客户端会话及本轮会话可用的工具。
 *
 * @author LTWind
 * @date 2026/12/02
 */
@Service
public class McpClientServiceImpl implements McpClientService {
    private final McpSyncClient mcpSyncClient;

    public McpClientServiceImpl(McpSyncClient mcpSyncClient) {
        this.mcpSyncClient = mcpSyncClient;
    }

    @Override
    public Conversation open(String gateway, String apiKey) {
        return new ClientConversation(mcpSyncClient.open(gateway, apiKey));
    }

    /** 将调试回合的操作委托给已建立的 MCP 客户端会话。 */
    private record ClientConversation(McpSyncClient.Session session) implements Conversation {
        @Override
        public List<McpTool> tools() {
            return session.tools();
        }

        @Override
        public McpCallResult call(String name, String arguments) {
            return session.call(name, arguments);
        }

        @Override
        public void close() {
            session.close();
        }
    }
}
