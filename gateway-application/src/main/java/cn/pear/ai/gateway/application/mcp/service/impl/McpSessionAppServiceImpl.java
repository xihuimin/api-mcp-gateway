package cn.pear.ai.gateway.application.mcp.service.impl;

import cn.pear.ai.gateway.application.mcp.service.McpSessionAppService;
import cn.pear.ai.gateway.domain.mcp.service.McpSessionService;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;

/**
 * 通过会话领域服务检查和关闭客户端会话。
 *
 * @author LTWind
 * @date 2026/12/02
 */
@Service
@RequiredArgsConstructor
public class McpSessionAppServiceImpl implements McpSessionAppService {
    private final McpSessionService mcpSessionService;

    @Override
    public boolean active(String gateway, long keyId, String sessionId) {
        return mcpSessionService.active(gateway, keyId, sessionId);
    }

    @Override
    public boolean close(String gateway, long keyId, String sessionId) {
        return mcpSessionService.close(gateway, keyId, sessionId);
    }
}
