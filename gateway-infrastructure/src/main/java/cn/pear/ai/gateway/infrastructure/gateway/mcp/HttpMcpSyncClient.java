package cn.pear.ai.gateway.infrastructure.gateway.mcp;

import cn.pear.ai.gateway.domain.mcp.adapter.port.McpSyncClient;
import cn.pear.ai.gateway.domain.mcp.constant.McpProtocolConstants;
import cn.pear.ai.gateway.domain.mcp.model.valobj.McpCallResult;
import cn.pear.ai.gateway.domain.mcp.model.valobj.McpTool;
import cn.pear.ai.gateway.domain.support.constant.BizErrorCodeEnum;
import cn.pear.ai.gateway.domain.support.exception.BizException;
import cn.pear.ai.gateway.infrastructure.config.mcp.McpTransportProperties;
import cn.pear.ai.gateway.infrastructure.config.support.ChatProperties;
import cn.pear.ai.gateway.infrastructure.gateway.support.ai.ChatHttp;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 通过实际 MCP HTTP 端点执行调试回合。
 *
 * @author LTWind
 * @date 2026/11/25
 */
@Component
public class HttpMcpSyncClient implements McpSyncClient {
    private static final TypeReference<Map<String, Object>> SCHEMA = new TypeReference<>() {};
    private final ChatHttp chatHttp;
    private final ObjectMapper objectMapper;
    private final Environment environment;
    private final String baseUrl;
    private final String endpoint;

    public HttpMcpSyncClient(
            ChatHttp chatHttp,
            ObjectMapper objectMapper,
            Environment environment,
            ChatProperties chatProperties,
            McpTransportProperties mcpTransportProperties) {
        this.chatHttp = chatHttp;
        this.objectMapper = objectMapper;
        this.environment = environment;
        this.baseUrl = chatProperties.getMcpBaseUrl().strip().replaceAll("/+$", "");
        this.endpoint = mcpTransportProperties.endpoint().replaceAll("/+$", "");
    }

    @Override
    public Session open(String gateway, String apiKey) {
        // 地址只从服务器配置和已校验的网关标识生成。
        if (!gateway.matches("[A-Za-z0-9_-]{1,64}")) {
            throw new IllegalArgumentException("Invalid gateway identifier");
        }
        String port = environment.getProperty("local.server.port", environment.getProperty("server.port", "8080"));
        String origin = baseUrl.isBlank() ? "http://127.0.0.1:" + port : baseUrl;
        var session = new HttpSession(URI.create(origin + endpoint + "/" + gateway), apiKey);
        session.initialize();
        return session;
    }

    /**
     * 保存服务端下发的会话头及本回合的消息序号。
     *
     * @author LTWind
     * @date 2026/11/25
     */
    private final class HttpSession implements Session {
        private final URI uri;
        private final String key;
        private String sessionId;
        private int requestId;

        HttpSession(URI uri, String key) {
            this.uri = uri;
            this.key = key;
        }

        void initialize() {
            var response = send(McpProtocolConstants.INITIALIZE_METHOD, Map.of("protocolVersion", McpProtocolConstants.MCP_PROTOCOL_VERSION,
                    "capabilities", Map.of(), "clientInfo", Map.of("name", "Gateway Debug", "version", "1.0")), true);
            sessionId = response.headers().firstValue(McpProtocolConstants.MCP_SESSION_ID_HEADER).orElse(null);
            try {
                if (sessionId == null || sessionId.isBlank() || !read(response).path("result").isObject()) {
                    throw failure("MCP 初始化未返回有效会话。");
                }
                var initialized = send(McpProtocolConstants.NOTIFICATIONS_METHOD, Map.of(), false);
                if (initialized.statusCode() != 202) {
                    throw failure("MCP 网关未接受初始化通知。");
                }
            } catch (BizException failed) {
                if (failed.errorCode().isChatFailure()) {
                    close();
                }
                throw failed;
            }
        }

        @Override
        public List<McpTool> tools() {
            var response = send(McpProtocolConstants.LIST_TOOLS_METHOD, Map.of(), true);
            JsonNode entries = read(response).path("result").path("tools");
            if (!entries.isArray()) {
                throw failure("MCP 网关未返回有效的工具列表。");
            }
            List<McpTool> tools = new ArrayList<>();
            for (JsonNode entry : entries) {
                JsonNode schema = entry.path("inputSchema");
                String name = entry.path("name").asText("");
                if (name.matches("[A-Za-z0-9_-]{1,64}") && schema.isObject()) {
                    tools.add(new McpTool(
                            name, entry.path("description").textValue(), objectMapper.convertValue(schema, SCHEMA)));
                }
            }
            return tools;
        }

        @Override
        public McpCallResult call(String name, String arguments) {
            JsonNode args;
            try {
                args = objectMapper.reader().with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS).readTree(arguments);
            } catch (JsonProcessingException invalid) {
                return invalidArguments();
            }
            if (args == null || !args.isObject()) {
                return invalidArguments();
            }
            try {
                var response = send(McpProtocolConstants.CALL_TOOL_METHOD, Map.of("name", name, "arguments", args), true);
                JsonNode reply = read(response);
                if (reply.path("error").isObject()) {
                    JsonNode error = reply.path("error");
                    return new McpCallResult(error.path("message").asText("MCP 工具调用被拒绝。"),
                            true, error.path("code").asText(null));
                }
                JsonNode result = reply.path("result");
                JsonNode content = result.path("content");
                if (!content.isArray()) {
                    return new McpCallResult(
                            BizErrorCodeEnum.INVALID_MCP_RESPONSE.defaultMessage(), true, BizErrorCodeEnum.INVALID_MCP_RESPONSE.code());
                }
                String text = content.size() == 1 && content.get(0).path("text").isTextual()
                        ? content.get(0).path("text").asText() : content.toString();
                boolean failed = result.path("isError").asBoolean();
                return new McpCallResult(text, failed, failed ? errorCode(text) : null);
            } catch (BizException failed) {
                if (!failed.errorCode().isChatFailure()) {
                    throw failed;
                }
                return new McpCallResult(failed.getMessage(), true, failed.errorCode().code());
            }
        }

        @Override
        public void close() {
            if (sessionId != null) {
                try {
                    chatHttp.send(request(Duration.ofSeconds(3)).DELETE().build(),
                            BizErrorCodeEnum.AI_MCP_REQUEST_FAILED, "无法关闭 MCP 会话。");
                } catch (BizException unavailable) {
                    if (!unavailable.errorCode().isChatFailure()) {
                        throw unavailable;
                    }
                    // 无法送达 DELETE 时，Redis 会话按原 TTL 过期。
                }
            }
        }

        private HttpRequest.Builder request(Duration timeout) {
            var builder = HttpRequest.newBuilder(uri).timeout(timeout)
                    .header("Authorization", "Bearer " + key)
                    .header("Accept", "application/json, text/event-stream");
            if (sessionId != null) {
                builder.header(McpProtocolConstants.MCP_SESSION_ID_HEADER, sessionId);
            }
            return builder;
        }

        private HttpResponse<String> send(String method, Map<String, ?> params, boolean request) {
            ObjectNode message = objectMapper.createObjectNode().put("jsonrpc", McpProtocolConstants.JSON_RPC_VERSION).put("method", method);
            if (request) {
                message.put("id", ++requestId);
            }
            if (!params.isEmpty()) {
                message.set("params", objectMapper.valueToTree(params));
            }
            var response = chatHttp.send(
                    request(Duration.ofSeconds(30))
                            .header("Content-Type", "application/json")
                            .POST(HttpRequest.BodyPublishers.ofString(message.toString())).build(),
                    BizErrorCodeEnum.AI_MCP_REQUEST_FAILED, BizErrorCodeEnum.AI_MCP_REQUEST_FAILED.defaultMessage());
            int status = response.statusCode();
            if (status == 401 || status == 403) {
                throw new BizException(BizErrorCodeEnum.AI_MCP_KEY_REJECTED);
            }
            if (status < 200 || status >= 300) {
                throw failure("MCP 网关返回 HTTP " + status + "。");
            }
            return response;
        }

        private JsonNode read(HttpResponse<String> response) {
            String invalidJson = "MCP 网关返回了无效 JSON。";
            String type = response.headers().firstValue("Content-Type").orElse("").split(";", 2)[0].strip();
            if ("text/event-stream".equalsIgnoreCase(type)) {
                StringBuilder data = new StringBuilder();
                for (String line : response.body().lines().toList()) {
                    if (line.startsWith("data:")) {
                        data.append(line.substring(line.startsWith("data: ") ? 6 : 5)).append('\n');
                    }
                    if (line.isEmpty() && !data.isEmpty()) {
                        // POST 可能附带通知。只取与本次请求 ID 匹配的响应。
                        JsonNode event = chatHttp.jsonBody(
                                data.toString(), BizErrorCodeEnum.AI_MCP_REQUEST_FAILED, invalidJson);
                        JsonNode reply = matchingReply(event);
                        if (reply != null) {
                            return reply;
                        }
                        data.setLength(0);
                    }
                }
            } else {
                JsonNode reply = matchingReply(
                        chatHttp.jsonBody(response.body(), BizErrorCodeEnum.AI_MCP_REQUEST_FAILED, invalidJson));
                if (reply != null) {
                    return reply;
                }
            }
            throw failure("MCP 网关未返回与本次请求匹配的响应。");
        }

        private JsonNode matchingReply(JsonNode message) {
            if (message != null && message.isObject() && McpProtocolConstants.JSON_RPC_VERSION.equals(message.path("jsonrpc").textValue())) {
                JsonNode id = message.path("id");
                if (id.isIntegralNumber() && id.canConvertToInt() && id.intValue() == requestId) {
                    return message;
                }
            }
            return null;
        }
    }

    private String errorCode(String value) {
        try {
            JsonNode detail = objectMapper.readTree(value);
            return detail == null ? null : detail.path("code").textValue();
        } catch (JsonProcessingException invalid) {
            return null;
        }
    }

    private static McpCallResult invalidArguments() {
        return new McpCallResult(
                BizErrorCodeEnum.INVALID_TOOL_ARGUMENTS.defaultMessage(), true, BizErrorCodeEnum.INVALID_TOOL_ARGUMENTS.code());
    }

    private static BizException failure(String message) {
        return new BizException(BizErrorCodeEnum.AI_MCP_REQUEST_FAILED, message);
    }
}
