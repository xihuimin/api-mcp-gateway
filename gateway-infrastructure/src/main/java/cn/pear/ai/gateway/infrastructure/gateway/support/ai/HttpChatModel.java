package cn.pear.ai.gateway.infrastructure.gateway.support.ai;

import static cn.pear.ai.gateway.domain.support.constant.BizErrorCodeEnum.AI_MODEL_NOT_CONFIGURED;
import static cn.pear.ai.gateway.domain.support.constant.BizErrorCodeEnum.AI_MODEL_REQUEST_FAILED;

import cn.pear.ai.gateway.domain.support.adapter.port.ChatModel;
import cn.pear.ai.gateway.domain.support.exception.BizException;
import cn.pear.ai.gateway.domain.support.model.valobj.ChatMessage;
import cn.pear.ai.gateway.domain.support.model.valobj.ChatToolDefinition;
import cn.pear.ai.gateway.domain.support.model.valobj.OptionalToolCall;
import cn.pear.ai.gateway.infrastructure.config.support.ChatProperties;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpRequest;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/**
 * 使用支持工具调用的 Chat Completions 兼容接口请求模型。
 *
 * @author LTWind
 * @date 2026/11/25
 */
@Component
public class HttpChatModel implements ChatModel {
    private final ChatHttp chatHttpClient;
    private final ObjectMapper objectMapper;
    private final URI endpoint;
    private final String model;
    private final String apiKey;

    HttpChatModel(ChatHttp chatHttpClient, ObjectMapper objectMapper, ChatProperties chatProperties) {
        this.chatHttpClient = chatHttpClient;
        this.objectMapper = objectMapper;
        this.endpoint = endpoint(chatProperties.getBaseUrl());
        this.model = chatProperties.getModel().strip();
        this.apiKey = chatProperties.getApiKey().strip();
    }

    @Override
    public boolean configured() {
        return endpoint != null && !model.isBlank() && !apiKey.isBlank();
    }

    @Override
    public String model() {
        return model;
    }

    @Override
    public ChatMessage complete(List<ChatMessage> messages, List<ChatToolDefinition> tools) {
        if (!configured()) {
            throw new BizException(AI_MODEL_NOT_CONFIGURED, "请检查后端的模型名、API 地址和模型 API Key。");
        }
        ObjectNode payload = objectMapper.createObjectNode().put("model", model);
        var history = payload.putArray("messages");
        messages.forEach(message -> history.add(wireMessage(message)));
        if (!tools.isEmpty()) {
            var definitions = payload.putArray("tools");
            for (ChatToolDefinition tool : tools) {
                var function = definitions.addObject().put("type", "function").putObject("function");
                function.put("name", tool.name());
                if (tool.description() != null) {
                    function.put("description", tool.description());
                }
                function.set("parameters", objectMapper.valueToTree(tool.inputSchema()));
            }
        }

        HttpRequest request = HttpRequest.newBuilder(endpoint).timeout(Duration.ofSeconds(45))
                .header("Content-Type", "application/json").header("Authorization", "Bearer " + apiKey)
                .POST(HttpRequest.BodyPublishers.ofString(payload.toString())).build();
        var response = chatHttpClient.send(request, AI_MODEL_REQUEST_FAILED, AI_MODEL_REQUEST_FAILED.defaultMessage());
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            throw failure("模型服务返回 HTTP " + response.statusCode() + "，请检查模型配置或用量。");
        }
        JsonNode body = chatHttpClient.jsonBody(response.body(), AI_MODEL_REQUEST_FAILED, "模型服务返回了无效 JSON。");
        if (body == null || !body.isObject()) {
            throw failure("模型服务未返回有效的回复对象。");
        }
        JsonNode reply = body.path("choices").path(0).path("message");
        List<OptionalToolCall> calls = new ArrayList<>();
        for (JsonNode item : reply.path("tool_calls")) {
            JsonNode function = item.path("function");
            String id = item.path("id").asText("");
            String name = function.path("name").asText("");
            String arguments = function.path("arguments").textValue();
            if (id.isBlank() || name.isBlank() || arguments == null) {
                throw failure("模型返回的工具调用缺少名称、参数或调用 ID。");
            }
            calls.add(new OptionalToolCall(id, name, arguments));
        }
        String text = reply.path("content").asText("").replace(apiKey, "[Model Key]");
        if (text.isBlank() && calls.isEmpty()) {
            throw failure("模型服务没有返回文字或工具调用。");
        }
        return new ChatMessage("assistant", text, calls, null);
    }

    private ObjectNode wireMessage(ChatMessage message) {
        ObjectNode wire = objectMapper.createObjectNode().put("role", message.role()).put("content", message.text());
        if (message.toolCallId() != null) {
            wire.put("tool_call_id", message.toolCallId());
        }
        if (!message.calls().isEmpty()) {
            var calls = wire.putArray("tool_calls");
            for (OptionalToolCall call : message.calls()) {
                calls.addObject().put("id", call.id()).put("type", "function").putObject("function")
                        .put("name", call.name()).put("arguments", call.arguments());
            }
        }
        return wire;
    }

    private static URI endpoint(String baseUrl) {
        try {
            URI base = URI.create(baseUrl.strip());
            if (base.getHost() == null || base.getRawUserInfo() != null || base.getRawQuery() != null
                    || base.getRawFragment() != null
                    || (!"http".equalsIgnoreCase(base.getScheme()) && !"https".equalsIgnoreCase(base.getScheme()))) {
                return null;
            }
            String url = base.toString().replaceAll("/+$", "");
            return URI.create(url.endsWith("/chat/completions") ? url : url + "/chat/completions");
        } catch (IllegalArgumentException invalid) {
            return null;
        }
    }

    private static BizException failure(String message) {
        return new BizException(AI_MODEL_REQUEST_FAILED, message);
    }
}
