package cn.pear.ai.gateway.application.mcp.service.message.impl;

import cn.pear.ai.gateway.application.mcp.command.McpMessageCommand;
import cn.pear.ai.gateway.application.mcp.constant.McpMethodEnum;
import cn.pear.ai.gateway.application.mcp.service.message.McpMessageHandler;
import cn.pear.ai.gateway.domain.mcp.constant.McpProtocolConstants;
import cn.pear.ai.gateway.domain.mcp.model.valobj.McpClientIdentity;
import cn.pear.ai.gateway.domain.mcp.model.valobj.McpMessageResponse;
import cn.pear.ai.gateway.domain.mcp.service.McpSessionService;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.net.HttpURLConnection;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 处理 initialize 握手，返回网关能力及新建的会话标识。
 *
 * @author LTWind
 * @date 2026/12/2
 */
@Service
@RequiredArgsConstructor
public class InitializeMessageHandler implements McpMessageHandler {
    private final McpSessionService mcpSessionService;

    @Override
    public McpMethodEnum method() {
        return McpMethodEnum.INITIALIZE;
    }

    @Override
    public McpMessageResponse handle(McpMessageCommand command) {
        Object id = command.message().id();
        if (command.sessionId() != null) {
            return McpMessageResponse.reply(McpMessageResponse.errorReply(id, -32600,
                    "Initialize must be a standalone request without a session"));
        }
        McpClientIdentity client = command.client();
        Map<String, Object> metadata = new LinkedHashMap<>();
        metadata.put("protocolVersion", McpProtocolConstants.MCP_PROTOCOL_VERSION);
        metadata.put("capabilities", Map.of("tools", Map.of()));
        metadata.put("serverInfo", Map.of("name", client.name(), "version", client.version()));
        if (client.description() != null) {
            metadata.put("instructions", client.description());
        }

        String newSessionId = mcpSessionService.open(client.gateway(), client.keyId());
        return new McpMessageResponse(HttpURLConnection.HTTP_OK, McpMessageResponse.resultReply(id, metadata),
                Map.of(McpProtocolConstants.MCP_SESSION_ID_HEADER, newSessionId));
    }
}
