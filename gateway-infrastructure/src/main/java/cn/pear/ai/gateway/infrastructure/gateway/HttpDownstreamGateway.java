package cn.pear.ai.gateway.infrastructure.gateway;

import cn.pear.ai.gateway.domain.gateway.DownstreamGateway;
import cn.pear.ai.gateway.domain.model.tool.DownstreamCallOptions;
import cn.pear.ai.gateway.domain.model.tool.DownstreamFailure;
import cn.pear.ai.gateway.domain.model.tool.DownstreamFailureCodeEnum;
import cn.pear.ai.gateway.domain.model.tool.DownstreamResult;
import cn.pear.ai.gateway.domain.model.tool.Tool;
import cn.pear.ai.gateway.domain.model.tool.ToolBinding;
import cn.pear.ai.gateway.domain.model.tool.ToolBindingLocationEnum;
import cn.pear.ai.gateway.infrastructure.config.DownstreamProperties;
import com.fasterxml.jackson.core.JsonPointer;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.networknt.schema.JsonSchemaFactory;
import com.networknt.schema.SpecVersion;

import io.github.resilience4j.core.IntervalFunction;
import io.github.resilience4j.retry.Retry;
import io.github.resilience4j.retry.RetryConfig;

import lombok.extern.slf4j.Slf4j;

import org.springframework.core.NestedExceptionUtils;
import org.springframework.stereotype.Component;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.ConnectException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.UnknownHostException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.nio.ByteBuffer;
import java.nio.CharBuffer;
import java.nio.channels.UnresolvedAddressException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.StringJoiner;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Flow;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.regex.Pattern;

/**
 * 校验已发布的 Schema，按绑定构造并发送 HTTP 请求。
 *
 * @author LTWind
 * @date 2026/11/20
 */
@Component
@Slf4j
public class HttpDownstreamGateway implements DownstreamGateway {
    private static final int MAX_BYTES = 64 * 1024;
    private static final Pattern VALIDATION_POINTER = Pattern.compile("#(?:/[A-Za-z0-9_-]{1,64}){1,8}");
    private final ObjectMapper objectMapper;
    private final DownstreamCallOptions defaultCallOptions;
    private final HttpClient client;
    private final DownstreamCircuitBreaker downstreamCircuitBreaker;
    private final JsonSchemaFactory schemas =
            JsonSchemaFactory.getInstance(SpecVersion.VersionFlag.V202012);

    HttpDownstreamGateway(
            DownstreamProperties downstreamProperties,
            ObjectMapper objectMapper,
            DownstreamCircuitBreaker downstreamCircuitBreaker) {
        this.defaultCallOptions = downstreamProperties.callOptions();
        this.objectMapper = objectMapper;
        this.downstreamCircuitBreaker = downstreamCircuitBreaker;
        client =
                HttpClient.newBuilder()
                        .followRedirects(HttpClient.Redirect.NEVER)
                        .build();
    }

    @Override
    public DownstreamResult invoke(long sourceId, Tool tool, Map<String, Object> arguments) {
        // 先按工具发布时保存的 Schema 校验实参，再构造 HTTP 请求。
        JsonNode args = objectMapper.valueToTree(arguments);
        JsonNode schema = objectMapper.valueToTree(tool.inputSchema());
        if (!schemas.getSchema(schema).validate(args).isEmpty()) {
            throw new IllegalArgumentException("Arguments do not match the published input schema");
        }
        DownstreamCallOptions options = defaultCallOptions.forOperation(tool.method(), tool.callOptions());
        HttpRequest request = request(tool, args, Duration.ofMillis(options.timeoutMs()));
        return downstreamCircuitBreaker.execute(sourceId, () -> sendWithRetry(tool, schema, request, options));
    }

    private DownstreamResult sendWithRetry(
            Tool tool, JsonNode schema, HttpRequest request, DownstreamCallOptions options) {
        if (options.retryCount() == 0) {
            return send(tool, schema, request);
        }
        IntervalFunction backoff = options.retryBackoffMs() == 0
                ? attempt -> 0L : IntervalFunction.ofExponentialBackoff(options.retryBackoffMs(), 2);
        RetryConfig retryConfig = RetryConfig.<DownstreamResult>custom()
                .maxAttempts(options.retryCount() + 1)
                .intervalFunction(backoff)
                .retryOnResult(result -> result.error() && result.failure().retryable()
                        && result.failure().code() != DownstreamFailureCodeEnum.DOWNSTREAM_RATE_LIMITED)
                .build();
        // 由调用线程等待退避，保留中断语义，无需为重试引入另一组执行线程。
        Retry.AsyncContext<DownstreamResult> retry = Retry.of("downstream-http", retryConfig).asyncContext();
        while (true) {
            DownstreamResult result = send(tool, schema, request);
            long waitMs = retry.onResult(result);
            if (waitMs < 0) {
                retry.onComplete();
                return result;
            }
            log.debug("Retrying downstream HTTP request: code={}, status={}, waitMs={}",
                    result.failure().code(), result.httpStatus(), waitMs);
            try {
                Thread.sleep(waitMs);
            } catch (InterruptedException interrupted) {
                return interruptedRequest();
            }
        }
    }

    private DownstreamResult send(Tool tool, JsonNode schema, HttpRequest request) {
        long timeoutMs = request.timeout().orElseThrow().toMillis();
        boolean retryableMethod = DownstreamCallOptions.isRetryableMethod(tool.method());
        var bodyBinding = tool.bindings().stream()
                .filter(binding -> binding.location() == ToolBindingLocationEnum.BODY)
                .findFirst();
        HttpResponse.BodyHandler<ResponseBody> bodyHandler = info -> {
            int status = info.statusCode();
            // 仅在已发布 JSON body 的工具收到 Problem Details 时读取可选的字段定位信息。
            boolean retainBody = status < 300 || (bodyBinding.isPresent()
                    && DownstreamFailureCodeEnum.forHttpStatus(status)
                            == DownstreamFailureCodeEnum.DOWNSTREAM_INVALID_INPUT
                    && info.headers().firstValue("Content-Type").orElse("").split(";", 2)[0]
                            .trim().equalsIgnoreCase("application/problem+json"));
            return new LimitedBody(retainBody);
        };
        var pending = client.sendAsync(request, bodyHandler);
        try {
            // HttpRequest 的超时和 Future 等待共用单次预算，后者覆盖读取响应体。
            var response = pending.get(timeoutMs, TimeUnit.MILLISECONDS);
            int status = response.statusCode();
            ResponseBody body = response.body();
            if (status >= 200 && status < 300) {
                return new DownstreamResult(body.text(), status, null);
            }
            List<String> invalidFields = bodyBinding.isPresent() && !body.truncated() && body.bytes().length > 0
                    ? invalidFields(schema, bodyBinding.orElseThrow().argumentPath(), body.bytes())
                    : List.of();
            boolean retryable = retryableMethod && (status == 429 || status == 500 || status >= 502 && status <= 504);
            Long retryAfter = status == 429 || status == 503
                    ? response.headers().firstValue("Retry-After")
                            .map(HttpDownstreamGateway::retryAfterSeconds).orElse(null)
                    : null;
            return new DownstreamResult(null, status, new DownstreamFailure(
                    DownstreamFailureCodeEnum.forHttpStatus(status), retryable, null, retryAfter, invalidFields));
        } catch (ExecutionException | TimeoutException failure) {
            pending.cancel(true);
            Throwable failureCause = NestedExceptionUtils.getMostSpecificCause(failure);
            log.warn("Downstream request failed: cause={}, timeoutMs={}",
                    failureCause.getClass().getSimpleName(), timeoutMs);
            DownstreamFailureCodeEnum code = requestFailureCode(failure);
            boolean timedOut = code == DownstreamFailureCodeEnum.DOWNSTREAM_TIMEOUT;
            boolean retryable = retryableMethod
                    && (timedOut || code == DownstreamFailureCodeEnum.DOWNSTREAM_CONNECTION_FAILED);
            return new DownstreamResult(null, null, new DownstreamFailure(
                    code, retryable, timedOut ? timeoutMs : null, null, List.of()));
        } catch (InterruptedException interrupted) {
            pending.cancel(true);
            return interruptedRequest();
        }
    }

    private static DownstreamResult interruptedRequest() {
        Thread.currentThread().interrupt();
        log.warn("Downstream request interrupted");
        return new DownstreamResult(null, null, new DownstreamFailure(
                DownstreamFailureCodeEnum.DOWNSTREAM_INTERRUPTED, false, null, null, List.of()));
    }

    private static DownstreamFailureCodeEnum requestFailureCode(Throwable failure) {
        for (Throwable cause = failure; cause != null && cause.getCause() != cause; cause = cause.getCause()) {
            if (cause instanceof TimeoutException || cause instanceof HttpTimeoutException) {
                return DownstreamFailureCodeEnum.DOWNSTREAM_TIMEOUT;
            }
            if (cause instanceof ConnectException || cause instanceof UnknownHostException
                    || cause instanceof UnresolvedAddressException) {
                return DownstreamFailureCodeEnum.DOWNSTREAM_CONNECTION_FAILED;
            }
        }
        return DownstreamFailureCodeEnum.DOWNSTREAM_REQUEST_FAILED;
    }

    private static Long retryAfterSeconds(String value) {
        String header = value.trim();
        try {
            if (header.matches("[0-9]+")) {
                return Long.parseLong(header);
            }
            long retryAt = ZonedDateTime.parse(header, DateTimeFormatter.RFC_1123_DATE_TIME).toEpochSecond();
            return Math.max(0L, retryAt - Instant.now().getEpochSecond());
        } catch (NumberFormatException | DateTimeParseException ignored) {
            return null;
        }
    }

    private List<String> invalidFields(JsonNode schema, String bodyPath, byte[] responseBody) {
        JsonNode bodySchema = schema;
        for (var pointer = JsonPointer.compile(bodyPath); !pointer.matches(); pointer = pointer.tail()) {
            bodySchema = bodySchema.path("properties").path(pointer.getMatchingProperty());
        }
        JsonNode problem;
        try {
            problem = objectMapper.readTree(responseBody);
        } catch (IOException ignored) {
            return List.of();
        }
        if (problem == null || !problem.path("errors").isArray()) {
            return List.of();
        }
        var fields = new LinkedHashSet<String>();
        for (JsonNode error : problem.path("errors")) {
            String pointer = error.path("pointer").textValue();
            if (pointer == null || !VALIDATION_POINTER.matcher(pointer).matches()) {
                continue;
            }
            JsonNode fieldSchema = bodySchema;
            for (String segment : pointer.substring(2).split("/")) {
                fieldSchema = fieldSchema.path("properties").path(segment);
            }
            // 只输出已发布 Schema 中的字段路径，忽略下游提供的 detail 和其他自由文本。
            if (fieldSchema.isObject()) {
                fields.add(bodyPath + pointer.substring(1));
                if (fields.size() == 10) {
                    break;
                }
            }
        }
        return List.copyOf(fields);
    }

    private HttpRequest request(Tool tool, JsonNode args, Duration timeout) {
        String path = tool.path();
        var query = new StringJoiner("&");
        var cookies = new StringJoiner("; ");
        var builder = HttpRequest.newBuilder();
        JsonNode body = null;
        if (tool.callOptions().get("headers") instanceof Map<?, ?> fixed) {
            fixed.forEach((name, value) -> builder.header(name.toString(), value.toString()));
        }
        // argumentPath 是 MCP 入参的 JSON Pointer。比如 /query_id 从 args 中取出 query_id 的值。
        // location 决定写到 HTTP 的哪个位置，destination 是下游参数名，例如查询参数 id。
        for (var binding : tool.bindings()) {
            JsonNode value = args.at(binding.argumentPath());
            // 必填项已经过 Schema 校验，这里跳过未传入的可选项。
            if (value.isMissingNode()) {
                continue;
            }
            String name = binding.destination();
            switch (binding.location()) {
                case PATH -> {
                    String segment = value.asText();
                    if (segment.equals(".") || segment.equals("..") || segment.isEmpty()) {
                        throw new IllegalArgumentException("Invalid path segment");
                    }
                    // 将值里的斜杠按数据编码，使实参始终占用一个路径段。
                    path = path.replace("{" + name + "}", encode(segment).replace("+", "%20"));
                }
                case QUERY -> addQueryParameter(query, binding, value);
                case HEADER -> builder.header(name, value.asText());
                case COOKIE -> cookies.add(name + "=" + encode(value.asText()));
                case BODY -> {
                    // 空 destination 表示此值就是整段 JSON 请求体。
                    if (!name.isEmpty()) {
                        throw new IllegalStateException("Unsupported stored body binding");
                    }
                    body = value;
                }
            }
        }
        if (cookies.length() > 0) {
            builder.header("Cookie", cookies.toString());
        }
        var payload = HttpRequest.BodyPublishers.noBody();
        if (body != null) {
            builder.header("Content-Type", "application/json");
            payload = HttpRequest.BodyPublishers.ofString(body.toString());
        }
        // query 已用 & 连接各键值对。有查询参数时才在下游路径后加 ?。
        return builder.uri(
                        URI.create(tool.baseUrl() + path + (query.length() > 0 ? "?" + query : "")))
                .method(tool.method(), payload)
                .timeout(timeout)
                .build();
    }

    private void addQueryParameter(StringJoiner query, ToolBinding binding, JsonNode value) {
        // 标量直接生成一个键值对，空数组直接跳过。
        if (!value.isArray()) {
            query.add(encode(binding.destination()) + "=" + encode(value.asText()));
            return;
        }
        if (value.isEmpty()) {
            return;
        }
        // style 和 explode 由导入阶段写入绑定。缺省按 form 和 explode=true 处理。
        JsonNode serialization;
        try {
            serialization = objectMapper.readTree(Objects.toString(binding.serialization(), "{}"));
        } catch (JsonProcessingException invalid) {
            throw new IllegalStateException("Invalid stored query array serialization", invalid);
        }
        String prefix = encodeQueryArrayComponent(binding.destination()) + "=";
        String style = serialization.path("style").asText("form");
        if ("form".equals(style) && serialization.path("explode").asBoolean(true)) {
            // 每个元素各生成一个同名键值对，例如 status=paid&status=delivered。
            for (JsonNode item : value) {
                query.add(prefix + encodeQueryArrayComponent(item.asText()));
            }
            return;
        }

        // 分隔形式只生成一个键值对。比如 form 且 explode=false 时得到 status=paid,delivered。
        String delimiter = switch (style) {
            case "form" -> ",";
            case "spaceDelimited" -> "%20";
            case "pipeDelimited" -> "%7C";
            default -> throw new IllegalStateException("Unsupported stored query array style");
        };
        var items = new StringJoiner(delimiter);
        for (JsonNode item : value) {
            // 先编码元素，再用分隔符拼接。元素里的逗号会写成 %2C，与分隔用的逗号区分。
            String encoded = encodeQueryArrayComponent(item.asText());
            // 空格与竖线作为分隔符时也要编码，编码后无法区分它们在元素内的用法。
            if (encoded.contains(delimiter)) {
                throw new IllegalArgumentException("Query array item contains its delimiter");
            }
            items.add(encoded);
        }
        query.add(prefix + items);
    }

    private static String encodeQueryArrayComponent(String value) {
        return encode(value).replace("+", "%20").replace("*", "%2A").replace("%7E", "~");
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    /**
     * 一次 HTTP 响应的有界缓冲结果。
     *
     * @author LTWind
     * @date 2026/11/26
     */
    private record ResponseBody(byte[] bytes, boolean truncated) {
        String text() {
            if (!truncated) {
                return new String(bytes, StandardCharsets.UTF_8);
            }
            // 截断点可能落在一个多字节字符中间，保留之前完整的字符。
            CharBuffer text = CharBuffer.allocate(bytes.length);
            StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPLACE)
                    .onUnmappableCharacter(CodingErrorAction.REPLACE)
                    .decode(ByteBuffer.wrap(bytes), text, false);
            return text.flip() + "\n\n[Response truncated after " + MAX_BYTES + " bytes.]";
        }
    }

    /**
     * 保留响应体的有界前缀，超限时取消订阅。
     *
     * @author LTWind
     * @date 2026/11/21
     */
    private static final class LimitedBody implements HttpResponse.BodySubscriber<ResponseBody> {
        private final CompletableFuture<ResponseBody> body = new CompletableFuture<>();
        private final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        private final boolean retainBody;
        private int received;
        private Flow.Subscription subscription;

        private LimitedBody(boolean retainBody) {
            this.retainBody = retainBody;
        }

        @Override
        public CompletionStage<ResponseBody> getBody() {
            return body;
        }

        @Override
        public void onSubscribe(Flow.Subscription subscription) {
            this.subscription = subscription;
            subscription.request(1);
        }

        @Override
        public void onNext(List<ByteBuffer> chunks) {
            for (var chunk : chunks) {
                int length = Math.min(chunk.remaining(), MAX_BYTES - received);
                received += length;
                if (retainBody) {
                    byte[] buffer = new byte[length];
                    chunk.get(buffer);
                    bytes.writeBytes(buffer);
                } else {
                    chunk.position(chunk.position() + length);
                }
                if (chunk.hasRemaining()) {
                    body.complete(new ResponseBody(bytes.toByteArray(), true));
                    subscription.cancel();
                    return;
                }
            }
            subscription.request(1);
        }

        @Override
        public void onError(Throwable failure) {
            body.completeExceptionally(failure);
        }

        @Override
        public void onComplete() {
            body.complete(new ResponseBody(bytes.toByteArray(), false));
        }
    }
}
