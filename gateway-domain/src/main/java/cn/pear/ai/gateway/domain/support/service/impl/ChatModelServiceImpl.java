package cn.pear.ai.gateway.domain.support.service.impl;

import cn.pear.ai.gateway.domain.support.adapter.port.ChatModel;
import cn.pear.ai.gateway.domain.support.constant.BizErrorCodeEnum;
import cn.pear.ai.gateway.domain.support.exception.BizException;
import cn.pear.ai.gateway.domain.support.model.valobj.ChatMessage;
import cn.pear.ai.gateway.domain.support.model.valobj.ChatToolDefinition;
import cn.pear.ai.gateway.domain.support.service.ChatModelService;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 校验模型可用性并生成下一轮模型回复。
 *
 * @author LTWind
 * @date 2026/12/02
 */
@Service
public class ChatModelServiceImpl implements ChatModelService {
    private final ChatModel chatModel;

    public ChatModelServiceImpl(ChatModel chatModel) {
        this.chatModel = chatModel;
    }

    @Override
    public String model() {
        return chatModel.model();
    }

    @Override
    public boolean configured() {
        return chatModel.configured();
    }

    @Override
    public void requireReady(List<ChatMessage> history) {
        if (!configured()) {
            throw new BizException(BizErrorCodeEnum.AI_MODEL_NOT_CONFIGURED);
        }
        if (history.isEmpty() || !"user".equals(history.get(history.size() - 1).role())) {
            throw new IllegalArgumentException("Chat must end with a user message");
        }
    }

    @Override
    public ChatMessage complete(List<ChatMessage> messages, List<ChatToolDefinition> tools) {
        return chatModel.complete(messages, tools);
    }
}
