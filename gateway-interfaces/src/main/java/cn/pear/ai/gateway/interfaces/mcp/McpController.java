package cn.pear.ai.gateway.interfaces.mcp;

import cn.pear.ai.gateway.application.access.service.AccessAppService;
import cn.pear.ai.gateway.application.mcp.command.McpMessageCommand;
import cn.pear.ai.gateway.application.mcp.service.McpMessageAppService;
import cn.pear.ai.gateway.application.mcp.service.McpSessionAppService;
import cn.pear.ai.gateway.domain.mcp.constant.McpProtocolConstants;
import cn.pear.ai.gateway.domain.mcp.model.valobj.McpClientIdentity;
import cn.pear.ai.gateway.domain.mcp.model.valobj.McpMessageResponse;
import cn.pear.ai.gateway.domain.mcp.model.valobj.McpRequestPayload;
import cn.pear.ai.gateway.domain.support.constant.BizErrorCodeEnum;
import cn.pear.ai.gateway.domain.support.exception.BizException;
import cn.pear.ai.gateway.interfaces.mcp.config.McpHttpProperties;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import org.springframework.http.*;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.*;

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
    private static final MediaType SSE_UTF8 = new MediaType(MediaType.TEXT_EVENT_STREAM, StandardCharsets.UTF_8);

    private final McpMessageAppService mcpMessageAppService;
    private final McpSessionAppService mcpSessionAppService;
    private final ObjectMapper objectMapper;
    private final AccessAppService accessAppService;
    private final Set<String> allowedOrigins;

    public McpController(
            McpMessageAppService mcpMessageAppService,
            McpSessionAppService mcpSessionAppService,
            ObjectMapper objectMapper,
            AccessAppService accessAppService,
            McpHttpProperties mcpHttpProperties) {
        this.accessAppService = accessAppService;
        this.mcpMessageAppService = mcpMessageAppService;
        this.mcpSessionAppService = mcpSessionAppService;
        this.objectMapper = objectMapper;
        this.allowedOrigins = Arrays.stream(mcpHttpProperties.allowedOrigins().split(","))
                .map(String::strip)
                .filter(origin -> !origin.isEmpty())
                .collect(Collectors.toUnmodifiableSet());
    }

    /**
     * 校验单条 JSON-RPC 消息后再鉴权，按 Accept 返回 JSON 或 SSE。
     * 初始化成功时通过响应头下发会话标识。收到通知时返回 202 空响应。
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
        McpRequestPayload request = readRequest(raw);
        String authorization = headers.getFirst(HttpHeaders.AUTHORIZATION);
        String sessionId = sessionId(headers);
        validateEndpoint(gateway, headers);
        MediaType responseType = responseType(headers.getAccept());
        if (responseType == null) {
            return ResponseEntity.status(HttpStatus.NOT_ACCEPTABLE).build();
        }
        if (request.rejection() != null) {
            return respond(request.rejection(), responseType);
        }

        McpClientIdentity client;
        try {
            client = accessAppService.authorize(authorization, gateway);
        } catch (BizException denied) {
            mcpMessageAppService.auditAuthorizationFailure(request.message(), gateway, denied);
            throw denied;
        }
        McpMessageResponse result = mcpMessageAppService.handleMessage(
                new McpMessageCommand(request.message(), client, sessionId));
        return respond(result, responseType);
    }

    /**
     * 终止当前 Key 在目标网关持有的会话。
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
        var client = accessAppService.authorize(headers.getFirst(HttpHeaders.AUTHORIZATION), gateway);
        String sessionId = sessionId(headers);
        if (sessionId == null) {
            return ResponseEntity.badRequest().build();
        }
        return mcpSessionAppService.close(client.gateway(), client.keyId(), sessionId)
                ? ResponseEntity.noContent().build()
                : ResponseEntity.notFound().build();
    }

    /**
     * POST 提供 SSE，独立 GET 在鉴权并检查会话后返回允许的方法。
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
        var client = accessAppService.authorize(headers.getFirst(HttpHeaders.AUTHORIZATION), gateway);
        String sessionId = sessionId(headers);
        if (sessionId != null && !mcpSessionAppService.active(client.gateway(), client.keyId(), sessionId)) {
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
                || (origins != null && (origins.size() != 1 || !allowedOrigins.contains(origins.get(0))))) {
            throw new BizException(BizErrorCodeEnum.FORBIDDEN);
        }
    }

    private static String sessionId(HttpHeaders headers) {
        List<String> values = headers.get(McpProtocolConstants.MCP_SESSION_ID_HEADER);
        if (values == null || values.isEmpty()) {
            return null;
        }
        // 多个同名头无法确定会话，按未知会话处理。
        if (values.size() != 1) {
            return "";
        }
        return values.get(0).isBlank() ? null : values.get(0);
    }

    private McpRequestPayload readRequest(byte[] raw) throws IOException {
        if (raw == null) {
            return McpRequestPayload.PARSE_ERROR;
        }
        try {
            Object value = objectMapper.readerFor(Object.class)
                    .with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS).readValue(raw);
            return McpRequestPayload.fromJson(value);
        } catch (JsonProcessingException invalid) {
            return McpRequestPayload.PARSE_ERROR;
        }
    }

    /**
     * 按协商好的媒体类型编码响应，并在初始化成功时写入会话头。
     *
     * @param result 应用服务的分发结果或请求的协议错误
     * @param responseType 已协商的 JSON 或 SSE 媒体类型
     * @return 包含状态、会话头及可选正文的 HTTP 响应
     * @throws JsonProcessingException 无法将回复序列化为 SSE 数据时抛出
     */
    private ResponseEntity<?> respond(McpMessageResponse result, MediaType responseType) throws JsonProcessingException {
        ResponseEntity.BodyBuilder response = ResponseEntity.status(result.httpStatus());
        result.headers().forEach((name, value) -> response.header(name, value));
        if (result.reply() == null) {
            // 空响应在 SSE 下也没有事件帧。
            return response.build();
        }
        response.contentType(responseType).cacheControl(CacheControl.noStore()).varyBy(HttpHeaders.ACCEPT);
        if (responseType.equals(SSE_UTF8)) {
            // 每个 POST 自成一条 SSE 流，发送本条消息的结果后结束响应。
            String payload = objectMapper.writer().without(SerializationFeature.INDENT_OUTPUT)
                    .writeValueAsString(result.reply());
            return response.body("event: message\ndata: " + payload + "\n\n");
        }
        return response.body(result.reply());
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

    /**
     * 将 Spring 读取请求体失败转换为 JSON-RPC 解析错误。
     *
     * @return 含解析错误码的 HTTP 200 JSON 响应
     */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<Map<String, Object>> invalidJson() {
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_JSON).body(McpMessageResponse.PARSE_ERROR_REPLY);
    }
}
