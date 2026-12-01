package cn.pear.ai.gateway.interfaces.mcp;

import static cn.pear.ai.gateway.domain.mcp.constant.McpProtocolConstants.CALL_TOOL_METHOD;
import static cn.pear.ai.gateway.domain.mcp.constant.McpProtocolConstants.JSON_RPC_VERSION;
import static cn.pear.ai.gateway.domain.mcp.constant.McpProtocolConstants.MCP_SESSION_ID_HEADER;

import cn.pear.ai.gateway.application.access.service.AccessAppService;
import cn.pear.ai.gateway.application.mcp.service.McpToolCallAppService;
import cn.pear.ai.gateway.domain.mcp.model.valobj.McpClientIdentity;
import cn.pear.ai.gateway.domain.mcp.model.valobj.McpRequestPayload;
import cn.pear.ai.gateway.domain.mcp.service.McpMessageService;
import cn.pear.ai.gateway.domain.mcp.service.McpSessionService;
import cn.pear.ai.gateway.domain.support.constant.BizErrorCodeEnum;
import cn.pear.ai.gateway.domain.support.exception.BizException;
import cn.pear.ai.gateway.interfaces.mcp.config.McpHttpProperties;
import cn.pear.ai.gateway.interfaces.mcp.constant.McpSessionErrorCodeEnum;

import com.fasterxml.jackson.core.JsonProcessingException;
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
import java.util.Arrays;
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
    private static final Map<String, Object> PARSE_ERROR =
            error(NullNode.getInstance(), -32700, "Parse error");
    private static final MediaType SSE_UTF8 =
            new MediaType(MediaType.TEXT_EVENT_STREAM, StandardCharsets.UTF_8);

    private final McpToolCallAppService mcpToolCallAppService;
    private final McpMessageService mcpMessageService;
    private final ObjectMapper objectMapper;
    private final AccessAppService accessAppService;
    private final McpSessionService mcpSessionService;
    private final Set<String> allowedOrigins;

    public McpController(
            McpToolCallAppService mcpToolCallAppService,
            McpMessageService mcpMessageService,
            ObjectMapper objectMapper,
            AccessAppService accessAppService,
            McpSessionService mcpSessionService,
            McpHttpProperties mcpHttpProperties) {
        this.accessAppService = accessAppService;
        this.mcpToolCallAppService = mcpToolCallAppService;
        this.mcpMessageService = mcpMessageService;
        this.objectMapper = objectMapper;
        this.mcpSessionService = mcpSessionService;
        this.allowedOrigins =
                Arrays.stream(mcpHttpProperties.allowedOrigins().split(","))
                        .map(String::strip)
                        .filter(origin -> !origin.isEmpty())
                        .collect(Collectors.toUnmodifiableSet());
    }

    /**
     * 接收单条或批量 JSON-RPC 消息，按 Accept 返回 JSON 或 SSE。 初始化成功时通过响应头下发会话标识。仅包含通知时返回 202 空响应。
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
            @PathVariable String gateway,
            @RequestHeader HttpHeaders headers,
            @RequestBody(required = false) byte[] raw)
            throws IOException {
        long startedAtNanos = System.nanoTime();
        validateEndpoint(gateway, headers);
        McpClientIdentity client;
        try {
            client =
                    accessAppService.authorize(
                            headers.getFirst(HttpHeaders.AUTHORIZATION), gateway);
        } catch (BizException denied) {
            if (denied.errorCode().isAccessFailure()) {
                // 鉴权失败时只读取方法名，用于审计被拦截的工具调用。
                auditToolCalls(
                        readRequest(raw),
                        () ->
                                mcpToolCallAppService.auditRejectedCall(
                                        gateway, denied, startedAtNanos));
            }
            throw denied;
        }

        JsonNode request = readRequest(raw);
        String sessionId = sessionId(headers);
        // 先检查客户端提供的会话，让过期会话优先返回 404，再协商响应类型和分派消息。
        try {
            if (sessionId != null
                    && !mcpSessionService.active(client.gateway(), client.keyId(), sessionId)) {
                return rejectSession(
                        request,
                        client,
                        startedAtNanos,
                        McpSessionErrorCodeEnum.MCP_SESSION_NOT_FOUND);
            }
        } catch (BizException unavailable) {
            if (unavailable.errorCode() != BizErrorCodeEnum.MCP_SESSION_UNAVAILABLE) {
                throw unavailable;
            }
            return rejectSession(
                    request,
                    client,
                    startedAtNanos,
                    McpSessionErrorCodeEnum.MCP_SESSION_UNAVAILABLE);
        }

        MediaType responseType = responseType(headers.getAccept());
        if (responseType == null) {
            return ResponseEntity.status(HttpStatus.NOT_ACCEPTABLE).build();
        }
        if (request == null || request.isMissingNode()) {
            return respond(PARSE_ERROR, responseType, null);
        }
        var payload = McpRequestPayload.fromJson(objectMapper.convertValue(request, Object.class));
        var dispatched =
                mcpMessageService.dispatch(payload, client, sessionId != null, startedAtNanos);
        return switch (dispatched.status()) {
            case REPLY -> respond(dispatched.reply(), responseType, dispatched.newSessionId());
            case SESSION_REQUIRED ->
                    rejectSession(
                            request,
                            client,
                            startedAtNanos,
                            McpSessionErrorCodeEnum.MCP_SESSION_REQUIRED);
            case UNEXPECTED_CLIENT_RESPONSE -> ResponseEntity.badRequest().build();
        };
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
    public ResponseEntity<Void> close(
            @PathVariable String gateway, @RequestHeader HttpHeaders headers) {
        validateEndpoint(gateway, headers);
        McpClientIdentity client =
                accessAppService.authorize(headers.getFirst(HttpHeaders.AUTHORIZATION), gateway);
        String id = sessionId(headers);
        if (id == null) {
            return ResponseEntity.badRequest().build();
        }
        return mcpSessionService.close(client.gateway(), client.keyId(), id)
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
    public ResponseEntity<Void> listen(
            @PathVariable String gateway, @RequestHeader HttpHeaders headers) {
        validateEndpoint(gateway, headers);
        McpClientIdentity client =
                accessAppService.authorize(headers.getFirst(HttpHeaders.AUTHORIZATION), gateway);
        String id = sessionId(headers);
        if (id != null && !mcpSessionService.active(client.gateway(), client.keyId(), id)) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.status(HttpStatus.METHOD_NOT_ALLOWED)
                .header(HttpHeaders.ALLOW, "POST, DELETE")
                .build();
    }

    private void validateEndpoint(String gateway, HttpHeaders headers) {
        List<String> origins = headers.get(HttpHeaders.ORIGIN);
        // 原生客户端可省略 Origin。请求提供 Origin 时只接受一个精确匹配的来源。
        if (gateway.length() > 64
                || (origins != null
                        && (origins.size() != 1 || !allowedOrigins.contains(origins.get(0))))) {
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
            return raw == null
                    ? null
                    : objectMapper
                            .reader()
                            .with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
                            .readTree(raw);
        } catch (JsonProcessingException invalid) {
            return null;
        }
    }

    private ResponseEntity<Void> rejectSession(
            JsonNode request,
            McpClientIdentity client,
            long startedAtNanos,
            McpSessionErrorCodeEnum reason) {
        auditToolCalls(
                request,
                () ->
                        mcpToolCallAppService.auditBlockedCall(
                                client, reason.name(), startedAtNanos));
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

    /**
     * 将 Spring 读取请求体失败转换为 JSON-RPC 解析错误。
     *
     * @return 含解析错误码的 HTTP 200 JSON 响应
     */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<Map<String, Object>> invalidJson() {
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_JSON).body(PARSE_ERROR);
    }

    private ResponseEntity<?> respond(Object body, MediaType type, String newSession)
            throws JsonProcessingException {
        if (body == null) {
            return ResponseEntity.accepted().build();
        }
        ResponseEntity.BodyBuilder response =
                ResponseEntity.ok()
                        .contentType(type)
                        .cacheControl(CacheControl.noStore())
                        .varyBy(HttpHeaders.ACCEPT);
        if (newSession != null) {
            response.header(MCP_SESSION_ID_HEADER, newSession);
        }
        if (type.equals(SSE_UTF8)) {
            // 每个 POST 自成一条 SSE 流，发送完整结果或一组批量结果后结束响应。
            String payload =
                    objectMapper
                            .writer()
                            .without(SerializationFeature.INDENT_OUTPUT)
                            .writeValueAsString(body);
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

    private static Map<String, Object> error(JsonNode id, int code, String message) {
        return Map.of(
                "jsonrpc",
                JSON_RPC_VERSION,
                "id",
                id,
                "error",
                Map.of("code", code, "message", message));
    }
}
