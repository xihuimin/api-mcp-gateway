package cn.pear.ai.gateway.domain.mcp.service;

import static cn.pear.ai.gateway.domain.mcp.constant.McpProtocolConstants.CALL_TOOL_METHOD;
import static cn.pear.ai.gateway.domain.mcp.constant.McpProtocolConstants.INITIALIZE_METHOD;
import static cn.pear.ai.gateway.domain.mcp.constant.McpProtocolConstants.JSON_RPC_VERSION;
import static cn.pear.ai.gateway.domain.mcp.constant.McpProtocolConstants.LIST_TOOLS_METHOD;
import static cn.pear.ai.gateway.domain.mcp.constant.McpProtocolConstants.MCP_PROTOCOL_VERSION;

import cn.pear.ai.gateway.domain.mcp.adapter.port.McpToolCallPort;
import cn.pear.ai.gateway.domain.mcp.adapter.repository.McpToolCatalog;
import cn.pear.ai.gateway.domain.mcp.model.valobj.McpCallOutcome;
import cn.pear.ai.gateway.domain.mcp.model.valobj.McpClientIdentity;
import cn.pear.ai.gateway.domain.mcp.model.valobj.McpDispatchResult;
import cn.pear.ai.gateway.domain.mcp.model.valobj.McpRequestPayload;
import cn.pear.ai.gateway.domain.mcp.model.valobj.McpToolCall;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

public class McpMessageService {
    private static final int INVALID_REQUEST = -32600;
    private static final int METHOD_NOT_FOUND = -32601;
    private static final int INVALID_PARAMS = -32602;

    private final McpSessionService mcpSessionService;
    private final McpToolCatalog mcpToolCatalog;
    private final McpToolCallPort mcpToolCallPort;
    private final Function<Map<String, Object>, String> encodeFailure;

    public McpMessageService(
            McpSessionService mcpSessionService,
            McpToolCatalog mcpToolCatalog,
            McpToolCallPort mcpToolCallPort,
            Function<Map<String, Object>, String> encodeFailure) {
        this.mcpSessionService = mcpSessionService;
        this.mcpToolCatalog = mcpToolCatalog;
        this.mcpToolCallPort = mcpToolCallPort;
        this.encodeFailure = encodeFailure;
    }

    public McpDispatchResult dispatch(
            McpRequestPayload request, McpClientIdentity client, boolean active, long started) {
        boolean batch = request.json() instanceof List<?>;
        var messages = request.messages();
        if ((!batch && !(request.json() instanceof Map<?, ?>)) || messages.isEmpty()) {
            return new McpDispatchResult(McpDispatchResult.Status.REPLY, invalidRequest(), null);
        }
        boolean initializing = !active && request.standaloneInitialize();
        if (!active && !initializing) {
            return new McpDispatchResult(McpDispatchResult.Status.SESSION_REQUIRED, null, null);
        }
        for (Object item : messages) {
            if (item instanceof Map<?, ?> m
                    && JSON_RPC_VERSION.equals(m.get("jsonrpc"))
                    && m.containsKey("id")
                    && !m.containsKey("method")
                    && (m.containsKey("result") || m.containsKey("error"))) {
                return new McpDispatchResult(
                        McpDispatchResult.Status.UNEXPECTED_CLIENT_RESPONSE, null, null);
            }
        }
        var replies = new ArrayList<Map<String, Object>>();
        for (Object item : messages) {
            var reply = dispatchOne(item, client, started, initializing);
            if (reply != null) {
                replies.add(reply);
            }
        }
        if (replies.isEmpty()) {
            return new McpDispatchResult(McpDispatchResult.Status.REPLY, null, null);
        }
        var first = replies.get(0);
        String session =
                initializing && first.containsKey("result")
                        ? mcpSessionService.open(client.gateway(), client.keyId())
                        : null;
        return new McpDispatchResult(
                McpDispatchResult.Status.REPLY, batch ? replies : first, session);
    }

    private Map<String, Object> dispatchOne(
            Object message, McpClientIdentity client, long startedAtNanos, boolean initializing) {
        if (!(message instanceof Map<?, ?> request)
                || !JSON_RPC_VERSION.equals(request.get("jsonrpc"))
                || !(request.get("method") instanceof String method)) return invalidRequest();
        Object id = request.get("id");
        if (!request.containsKey("id")) {
            return null;
        }
        if (!(id instanceof String
                || id instanceof Integer
                || id instanceof Long
                || id instanceof java.math.BigInteger)) {
            return invalidRequest();
        }
        Object rawParams = request.get("params");
        if (request.containsKey("params") && !(rawParams instanceof Map<?, ?>)) {
            return error(id, INVALID_PARAMS, "params must be an object");
        }
        Map<?, ?> params = rawParams instanceof Map<?, ?> values ? values : Map.of();
        return switch (method) {
            case INITIALIZE_METHOD ->
                    initializing
                            ? initialize(id, params, client)
                            : error(
                                    id,
                                    INVALID_REQUEST,
                                    "Initialize must be a standalone request without a session");
            case "ping" -> result(id, Map.of());
            case LIST_TOOLS_METHOD ->
                    result(id, Map.of("tools", mcpToolCatalog.list(client.gateway())));
            case CALL_TOOL_METHOD -> callTool(id, params, client, startedAtNanos);
            default -> error(id, METHOD_NOT_FOUND, "Method not found");
        };
    }

    private Map<String, Object> initialize(Object id, Map<?, ?> params, McpClientIdentity client) {
        if (!(params.get("protocolVersion") instanceof String)) {
            return error(id, INVALID_PARAMS, "protocolVersion is required");
        }
        // 握手返回网关信息和能力，后续每个请求仍在 handle 中鉴权。
        Map<String, Object> metadata = new LinkedHashMap<>();
        metadata.put("protocolVersion", MCP_PROTOCOL_VERSION);
        metadata.put("capabilities", Map.of("tools", Map.of()));
        metadata.put("serverInfo", Map.of("name", client.name(), "version", client.version()));
        if (client.description() != null) {
            metadata.put("instructions", client.description());
        }
        return result(id, metadata);
    }

    private Map<String, Object> callTool(
            Object id, Map<?, ?> params, McpClientIdentity client, long startedAtNanos) {
        // 这里校验 JSON-RPC 参数的结构，工具的具体参数由下游适配器按已发布的 Schema 校验。
        Object name = params.get("name");
        Object args = params.get("arguments");
        if (!(name instanceof String toolName)
                || toolName.isBlank()
                || (params.containsKey("arguments") && !(args instanceof Map<?, ?>))) {
            mcpToolCallPort.auditInvalidArguments(client, startedAtNanos);
            return error(id, INVALID_PARAMS, "Expected a tool name and an arguments object");
        }
        // JSON object keys are strings after transport decoding.
        @SuppressWarnings("unchecked")
        Map<String, Object> arguments = args == null ? Map.of() : (Map<String, Object>) args;
        McpCallOutcome outcome =
                mcpToolCallPort.callTool(
                        client, new McpToolCall(toolName, arguments), startedAtNanos);
        // 工具名或参数无效时返回协议错误，调用被拦截或执行失败时通过 result.isError 表达。
        return switch (outcome.status()) {
            case UNKNOWN_TOOL, INVALID_ARGUMENTS -> error(id, INVALID_PARAMS, outcome.text());
            case SUCCESS -> toolResult(id, outcome.text(), false);
            case RATE_LIMITED, CALL_BLOCKED, DOWNSTREAM_ERROR ->
                    toolResult(id, toolErrorText(outcome), true);
        };
    }

    private Map<String, Object> toolResult(Object id, String text, boolean isError) {
        return result(
                id,
                Map.of(
                        "content",
                        List.of(Map.of("type", "text", "text", text)),
                        "isError",
                        isError));
    }

    private String toolErrorText(McpCallOutcome outcome) {
        // 仍使用 MCP 文本内容，固定字段让客户端也能按 JSON 读取诊断信息。
        var failure = outcome.failure();
        Map<String, Object> detail = new LinkedHashMap<>();
        detail.put("code", failure.code());
        detail.put("message", failure.message());
        detail.put("retryable", failure.retryable());
        if (outcome.downstreamStatus() != null) {
            detail.put("httpStatus", outcome.downstreamStatus());
        }
        if (failure.timeoutMs() != null) {
            detail.put("timeoutMs", failure.timeoutMs());
        }
        if (failure.retryAfterSeconds() != null) {
            detail.put("retryAfterSeconds", failure.retryAfterSeconds());
        }
        if (!failure.invalidFields().isEmpty()) {
            detail.put("invalidFields", failure.invalidFields());
        }
        return encodeFailure.apply(detail);
    }

    private static Map<String, Object> invalidRequest() {
        return error(null, INVALID_REQUEST, "Invalid JSON-RPC request");
    }

    private static Map<String, Object> error(Object id, int code, String message) {
        var reply = new LinkedHashMap<String, Object>();
        reply.put("jsonrpc", JSON_RPC_VERSION);
        reply.put("id", id);
        reply.put("error", Map.of("code", code, "message", message));
        return reply;
    }

    private static Map<String, Object> result(Object id, Object value) {
        return Map.of("jsonrpc", JSON_RPC_VERSION, "id", id, "result", value);
    }
}
