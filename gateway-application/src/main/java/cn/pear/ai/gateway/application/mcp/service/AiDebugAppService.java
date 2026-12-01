package cn.pear.ai.gateway.application.mcp.service;

import cn.pear.ai.gateway.application.mcp.dto.AiDebugConfigDTO;
import cn.pear.ai.gateway.application.mcp.dto.AiDebugTurnDTO;
import cn.pear.ai.gateway.domain.support.model.valobj.ChatMessage;

import java.util.List;

public interface AiDebugAppService {
    AiDebugConfigDTO config(long userId, String gateway);

    AiDebugTurnDTO chat(long userId, String gateway, String apiKey, List<ChatMessage> history);
}
