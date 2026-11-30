package cn.pear.ai.gateway.interfaces.mcp;

import static cn.pear.ai.gateway.domain.constant.McpProtocolConstants.CALL_TOOL_METHOD;
import static cn.pear.ai.gateway.domain.constant.McpProtocolConstants.INITIALIZE_METHOD;
import static cn.pear.ai.gateway.domain.constant.McpProtocolConstants.JSON_RPC_VERSION;
import static cn.pear.ai.gateway.domain.constant.McpProtocolConstants.LIST_TOOLS_METHOD;
import static cn.pear.ai.gateway.domain.constant.McpProtocolConstants.MCP_PROTOCOL_VERSION;
import static cn.pear.ai.gateway.domain.constant.McpProtocolConstants.MCP_SESSION_ID_HEADER;

import cn.pear.ai.gateway.application.command.CallToolCommand;
import cn.pear.ai.gateway.application.dto.CallToolResultDTO;
import cn.pear.ai.gateway.application.dto.McpClientIdentityDTO;
import cn.pear.ai.gateway.application.service.AccessAppService;
import cn.pear.ai.gateway.application.service.McpSessionAppService;
import cn.pear.ai.gateway.application.service.ToolAppService;
import cn.pear.ai.gateway.domain.constant.BizErrorCodeEnum;
import cn.pear.ai.gateway.domain.exception.BizException;
import cn.pear.ai.gateway.interfaces.mcp.config.McpHttpProperties;
import cn.pear.ai.gateway.interfaces.mcp.constant.McpSessionErrorCodeEnum;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.node.NullNode;

import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 处理通过 Streamable HTTP 传输的 JSON-RPC 格式 MCP 请求。
 *
 * @author LTWind
 * @date 2026/11/20
 */
@RestController
public class McpController {
    private static final String ENDPOINT = "${gateway.mcp.endpoint:/mcp}/{gateway:[A-Za-z0-9_-]+}";
    private static final int INVALID_REQUEST = -32600;
    private static final int METHOD_NOT_FOUND = -32601;
    private static final int INVALID_PARAMS = -32602;
    private static final Map<String, Object> PARSE_ERROR =
            error(NullNode.getInstance(), -32700, "Parse error");
    private static final Map<String, Object> INVALID_REQUEST_ERROR =
            error(NullNode.getInstance(), INVALID_REQUEST, "Invalid JSON-RPC request");
    private static final MediaType SSE_UTF8 = new MediaType(MediaType.TEXT_EVENT_STREAM, StandardCharsets.UTF_8);
    private static final TypeReference<Map<String, Object>> ARGUMENTS_TYPE = new TypeReference<>() {};

    private final ToolAppService toolAppService;
    private final ObjectMapper objectMapper;
    private final AccessAppService accessAppService;
    private final McpSessionAppService mcpSessionAppService;
    private final Set<String> allowedOrigins;

    public McpController(
            ToolAppService toolAppService,
            ObjectMapper objectMapper,
            AccessAppService accessAppService,
            McpSessionAppService mcpSessionAppService,
            McpHttpProperties mcpHttpProperties) {
        this.accessAppService = accessAppService;
        this.toolAppService = toolAppService;
        this.objectMapper = objectMapper;
        this.mcpSessionAppService = mcpSessionAppService;
        this.allowedOrigins = Arrays.stream(mcpHttpProperties.allowedOrigins().split(","))
                .map(String::strip)
                .filter(origin -> !origin.isEmpty())
                .collect(Collectors.toUnmodifiableSet());
    }

    /**
     * 接收单条或批量 JSON-RPC 消息，按 Accept 返回 JSON 或 SSE。
     * 初始化成功时通过响应头下发会话标识。仅包含通知时返回 202 空响应。
     *
     * @param gateway 目标网关标识
     * @param headers 包含 API Key、会话标识及传输协商信息的请求头
     * @param raw 尚未解析的 JSON-RPC 请求体，可为空
     * @return MCP 响应或鉴权、会话与传输校验对应的 HTTP 状态
     * @throws BizException Key、网关授权或 Origin 校验失败，或无法保存初始化会话时抛出
     * @throws IOException 无法读取请求体或序列化 SSE 数据时抛出
     */
    @PostMapping(path = ENDPOINT, consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<?> handle(
            @PathVariable String gateway, @RequestHeader HttpHeaders headers, @RequestBody(required = false) byte[] raw)
            throws IOException {
        long startedAtNanos = System.nanoTime();
        validateEndpoint(gateway, headers);
        McpClientIdentityDTO client;
        try {
            client = accessAppService.authorize(headers.getFirst(HttpHeaders.AUTHORIZATION), gateway);
        } catch (BizException denied) {
            if (denied.errorCode().isAccessFailure()) {
                // 鉴权失败时只读取方法名，用于审计被拦截的工具调用。
                auditToolCalls(readRequest(raw),
                        () -> toolAppService.auditRejectedCall(gateway, denied, startedAtNanos));
            }
            throw denied;
        }

        JsonNode request = readRequest(raw);
        String sessionId = sessionId(headers);
        // 先检查客户端提供的会话，让过期会话优先返回 404，再协商响应类型和分派消息。
        try {
            if (sessionId != null && !mcpSessionAppService.active(client, sessionId)) {
                return rejectSession(request, client, startedAtNanos, McpSessionErrorCodeEnum.MCP_SESSION_NOT_FOUND);
            }
        } catch (BizException unavailable) {
            if (unavailable.errorCode() != BizErrorCodeEnum.MCP_SESSION_UNAVAILABLE) {
                throw unavailable;
            }
            return rejectSession(request, client, startedAtNanos,
                    McpSessionErrorCodeEnum.MCP_SESSION_UNAVAILABLE);
        }

        MediaType responseType = responseType(headers.getAccept());
        if (responseType == null) {
            return ResponseEntity.status(HttpStatus.NOT_ACCEPTABLE).build();
        }
        if (request == null || request.isMissingNode()) {
            return respond(PARSE_ERROR, responseType, null);
        }
        boolean batch = request.isArray();
        if (batch ? request.isEmpty() : !request.isObject()) {
            return respond(INVALID_REQUEST_ERROR, responseType, null);
        }
        boolean initializing = sessionId == null && INITIALIZE_METHOD.equals(request.path("method").textValue());
        if (sessionId == null && !initializing) {
            return rejectSession(request, client, startedAtNanos, McpSessionErrorCodeEnum.MCP_SESSION_REQUIRED);
        }

        // 先检查整批消息，避免处理到一半才发现客户端发来了无法匹配的响应。
        for (JsonNode message : messages(request)) {
            if (isClientResponse(message)) {
                return ResponseEntity.badRequest().build();
            }
        }
        if (batch) {
            return respond(dispatchBatch(request, client, startedAtNanos), responseType, null);
        }
        Map<String, Object> reply = dispatch(request, client, startedAtNanos, initializing);
        // 只有初始化返回 result 时才写入 Redis，避免为无效握手分配会话。
        String newSession = initializing && reply != null && reply.containsKey("result")
                ? mcpSessionAppService.open(client) : null;
        return respond(reply, responseType, newSession);
    }

    /**
     * 终止当前 API Key 在目标网关持有的 MCP 会话。
     *
     * @param gateway 目标网关标识
     * @param headers 包含 API Key 和待终止会话标识的请求头
     * @return 终止成功返回 204，缺少会话标识返回 400，会话不可用返回 404
     * @throws BizException Key、网关授权或 Origin 校验失败，或无法删除会话时抛出
     */
    @DeleteMapping(ENDPOINT)
    public ResponseEntity<Void> close(@PathVariable String gateway, @RequestHeader HttpHeaders headers) {
        validateEndpoint(gateway, headers);
        McpClientIdentityDTO client = accessAppService.authorize(headers.getFirst(HttpHeaders.AUTHORIZATION), gateway);
        String id = sessionId(headers);
        if (id == null) {
            return ResponseEntity.badRequest().build();
        }
        return mcpSessionAppService.close(client, id)
                ? ResponseEntity.noContent().build()
                : ResponseEntity.notFound().build();
    }

    /**
     * 告知客户端该端点的 SSE 流由 POST 请求发起。
     *
     * @param gateway 目标网关标识
     * @param headers 包含 API Key 和可选会话标识的请求头
     * @return 鉴权通过后返回 405，提供的会话无效时返回 404
     * @throws BizException Key、网关授权或 Origin 校验失败，或无法查询会话时抛出
     */
    @GetMapping(ENDPOINT)
    public ResponseEntity<Void> listen(@PathVariable String gateway, @RequestHeader HttpHeaders headers) {
        validateEndpoint(gateway, headers);
        McpClientIdentityDTO client = accessAppService.authorize(headers.getFirst(HttpHeaders.AUTHORIZATION), gateway);
        String id = sessionId(headers);
        if (id != null && !mcpSessionAppService.active(client, id)) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.status(HttpStatus.METHOD_NOT_ALLOWED).header(HttpHeaders.ALLOW, "POST, DELETE").build();
    }

    private void validateEndpoint(String gateway, HttpHeaders headers) {
        List<String> origins = headers.get(HttpHeaders.ORIGIN);
        // 原生客户端可省略 Origin。请求提供 Origin 时只接受一个精确匹配的来源。
        if (gateway.length() > 64
                || (origins != null && (origins.size() != 1 || !allowedOrigins.contains(origins.get(0))))) {
            throw new BizException(BizErrorCodeEnum.FORBIDDEN);
        }
    }

    private static String sessionId(HttpHeaders headers) {
        List<String> values = headers.get(MCP_SESSION_ID_HEADER);
        if (values == null || values.isEmpty()) {
            return null;
        }
        // 多个同名头无法确定会话，按未知会话处理。
        if (values.size() != 1) {
            return "";
        }
        return values.get(0).isBlank() ? null : values.get(0);
    }

    private JsonNode readRequest(byte[] raw) throws IOException {
        try {
            // 一个请求体只能有一个 JSON 根值，批量消息必须用数组包裹。
            return raw == null ? null : objectMapper.reader()
                    .with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS).readTree(raw);
        } catch (JsonProcessingException invalid) {
            return null;
        }
    }

    private ResponseEntity<Void> rejectSession(
            JsonNode request, McpClientIdentityDTO client, long startedAtNanos, McpSessionErrorCodeEnum reason) {
        auditToolCalls(request, () -> toolAppService.auditBlockedCall(client, reason.name(), startedAtNanos));
        return ResponseEntity.status(reason.httpStatus()).build();
    }

    private static Iterable<JsonNode> messages(JsonNode request) {
        if (request == null) {
            return List.of();
        }
        return request.isArray() ? request : List.of(request);
    }

    private static void auditToolCalls(JsonNode request, Runnable audit) {
        for (JsonNode message : messages(request)) {
            if (CALL_TOOL_METHOD.equals(message.path("method").textValue())) {
                audit.run();
            }
        }
    }

    private static boolean isClientResponse(JsonNode request) {
        // 网关不发起服务端 JSON-RPC 请求，没有可匹配的客户端响应。
        return request.isObject() && JSON_RPC_VERSION.equals(request.path("jsonrpc").textValue())
                && request.has("id") && !request.has("method") && (request.has("result") || request.has("error"));
    }

    private List<Map<String, Object>> dispatchBatch(JsonNode batch, McpClientIdentityDTO client, long startedAtNanos) {
        List<Map<String, Object>> replies = new ArrayList<>();
        for (JsonNode item : batch) {
            Map<String, Object> reply = dispatch(item, client, startedAtNanos, false);
            if (reply != null) {
                replies.add(reply);
            }
        }
        // 整批都是通知时交由 HTTP 层返回 202，省去空的 JSON-RPC 数组。
        return replies.isEmpty() ? null : replies;
    }

    private Map<String, Object> dispatch(
            JsonNode request, McpClientIdentityDTO client, long startedAtNanos, boolean initializing) {
        JsonNode id = request.get("id");
        String method = request.path("method").textValue();
        if (!request.isObject()
                || !JSON_RPC_VERSION.equals(request.path("jsonrpc").textValue())
                || method == null
                || (id != null && !id.isTextual() && !id.isIntegralNumber())) {
            return INVALID_REQUEST_ERROR;
        }
        if (id == null) {
            // 通知既不生成响应，也不会进入工具执行分支。
            return null;
        }
        JsonNode params = request.path("params");
        if (!params.isMissingNode() && !params.isObject()) {
            return error(id, INVALID_PARAMS, "params must be an object");
        }
        return switch (method) {
            case INITIALIZE_METHOD -> initializing ? initialize(id, params, client)
                    : error(id, INVALID_REQUEST, "Initialize must be a standalone request without a session");
            case "ping" -> result(id, Map.of());
            case LIST_TOOLS_METHOD -> result(id, Map.of("tools", toolAppService.listTools(client)));
            case CALL_TOOL_METHOD -> callTool(id, params, client, startedAtNanos);
            default -> error(id, METHOD_NOT_FOUND, "Method not found");
        };
    }

    private Map<String, Object> initialize(
            JsonNode id, JsonNode params, McpClientIdentityDTO client) {
        if (!params.path("protocolVersion").isTextual()) {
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
            JsonNode id, JsonNode params, McpClientIdentityDTO client, long startedAtNanos) {
        // 这里校验 JSON-RPC 参数的结构，工具的具体参数由下游适配器按已发布的 Schema 校验。
        String toolName = params.path("name").textValue();
        JsonNode argumentNode = params.path("arguments");
        if (toolName == null
                || toolName.isBlank()
                || (!argumentNode.isMissingNode() && !argumentNode.isObject())) {
            toolAppService.auditInvalidArguments(client, startedAtNanos);
            return error(id, INVALID_PARAMS, "Expected a tool name and an arguments object");
        }
        Map<String, Object> arguments = argumentNode.isMissingNode()
                ? Map.of()
                : objectMapper.convertValue(argumentNode, ARGUMENTS_TYPE);
        CallToolResultDTO outcome = toolAppService.callTool(
                client, new CallToolCommand(toolName, arguments), startedAtNanos);
        // 工具名或参数无效时返回协议错误，调用被拦截或执行失败时通过 result.isError 表达。
        return switch (outcome.status()) {
            case UNKNOWN_TOOL, INVALID_ARGUMENTS -> error(id, INVALID_PARAMS, outcome.text());
            case SUCCESS -> toolResult(id, outcome.text(), false);
            case RATE_LIMITED, CALL_BLOCKED, DOWNSTREAM_ERROR -> toolResult(id, toolErrorText(outcome), true);
        };
    }

    private Map<String, Object> toolResult(JsonNode id, String text, boolean isError) {
        return result(id, Map.of(
                "content", List.of(Map.of("type", "text", "text", text)), "isError", isError));
    }

    private String toolErrorText(CallToolResultDTO outcome) {
        // 仍使用 MCP 文本内容，固定字段让客户端也能按 JSON 读取诊断信息。
        var failure = outcome.failure();
        var detail = objectMapper.createObjectNode()
                .put("code", failure.code())
                .put("message", failure.message())
                .put("retryable", failure.retryable());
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
            var fields = detail.putArray("invalidFields");
            failure.invalidFields().forEach(fields::add);
        }
        return detail.toString();
    }

    /**
     * 将 Spring 读取请求体失败转换为 JSON-RPC 解析错误。
     *
     * @return 含解析错误码的 HTTP 200 JSON 响应
     */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<Map<String, Object>> invalidJson() {
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_JSON).body(PARSE_ERROR);
    }

    private ResponseEntity<?> respond(Object body, MediaType type, String newSession) throws JsonProcessingException {
        if (body == null) {
            return ResponseEntity.accepted().build();
        }
        ResponseEntity.BodyBuilder response = ResponseEntity.ok().contentType(type)
                .cacheControl(CacheControl.noStore()).varyBy(HttpHeaders.ACCEPT);
        if (newSession != null) {
            response.header(MCP_SESSION_ID_HEADER, newSession);
        }
        if (type.equals(SSE_UTF8)) {
            // 每个 POST 自成一条 SSE 流，发送完整结果或一组批量结果后结束响应。
            String payload = objectMapper.writer().without(SerializationFeature.INDENT_OUTPUT).writeValueAsString(body);
            return response.body("event: message\ndata: " + payload + "\n\n");
        }
        return response.body(body);
    }

    private static MediaType responseType(List<MediaType> accepted) {
        if (accepted.isEmpty()) {
            return MediaType.APPLICATION_JSON;
        }
        double json = quality(accepted, MediaType.APPLICATION_JSON);
        double sse = quality(accepted, MediaType.TEXT_EVENT_STREAM);
        if (json == 0 && sse == 0) {
            return null;
        }
        // 优先级相同时继续使用 JSON，兼容原有直接读取 JSON 的客户端。
        return sse > json ? SSE_UTF8 : MediaType.APPLICATION_JSON;
    }

    private static double quality(List<MediaType> accepted, MediaType offered) {
        int specificity = -1;
        double quality = 0;
        for (MediaType range : accepted) {
            if (!range.includes(offered)) {
                continue;
            }
            // 先选最具体的媒体范围，再比较 q。显式 q=0 因此可以覆盖通配符。
            int rank = range.isWildcardType() ? 0 : range.isWildcardSubtype() ? 1 : 2;
            double candidateQuality = range.getQualityValue();
            if (rank > specificity || (rank == specificity && candidateQuality > quality)) {
                specificity = rank;
                quality = candidateQuality;
            }
        }
        return quality;
    }

    private static Map<String, Object> result(JsonNode id, Object result) {
        return Map.of("jsonrpc", JSON_RPC_VERSION, "id", id, "result", result);
    }

    private static Map<String, Object> error(JsonNode id, int code, String message) {
        return Map.of("jsonrpc", JSON_RPC_VERSION, "id", id, "error", Map.of("code", code, "message", message));
    }
}
