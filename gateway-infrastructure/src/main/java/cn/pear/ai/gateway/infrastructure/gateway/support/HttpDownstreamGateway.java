package cn.pear.ai.gateway.infrastructure.gateway.support;

import cn.pear.ai.gateway.domain.support.adapter.port.DownstreamHttpPort;
import cn.pear.ai.gateway.domain.support.model.valobj.BoundHttpRequest;
import cn.pear.ai.gateway.domain.support.model.valobj.DownstreamCallOptions;
import cn.pear.ai.gateway.domain.support.model.valobj.DownstreamFailure;
import cn.pear.ai.gateway.domain.support.model.valobj.DownstreamFailureCodeEnum;
import cn.pear.ai.gateway.domain.support.model.valobj.DownstreamResult;
import cn.pear.ai.gateway.infrastructure.config.support.DownstreamProperties;

import io.github.resilience4j.core.IntervalFunction;
import io.github.resilience4j.retry.Retry;
import io.github.resilience4j.retry.RetryConfig;

import lombok.extern.slf4j.Slf4j;

import org.springframework.core.NestedExceptionUtils;
import org.springframework.stereotype.Component;

import java.io.ByteArrayOutputStream;
import java.net.ConnectException;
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
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Flow;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * 校验已发布的 Schema，按绑定构造并发送 HTTP 请求。
 *
 * @author LTWind
 * @date 2026/11/20
 */
@Component
@Slf4j
public class HttpDownstreamGateway implements DownstreamHttpPort {
    private static final int MAX_BYTES = 64 * 1024;
    private final DownstreamCallOptions defaultCallOptions;
    private final HttpClient client;
    private final DownstreamCircuitBreaker downstreamCircuitBreaker;

    public HttpDownstreamGateway(
            DownstreamProperties downstreamProperties,
            DownstreamCircuitBreaker downstreamCircuitBreaker) {
        this.defaultCallOptions = downstreamProperties.callOptions();
        this.downstreamCircuitBreaker = downstreamCircuitBreaker;
        client = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NEVER).build();
    }

    @Override
    public DownstreamResult send(
            long sourceId, BoundHttpRequest bound) {
        var options = defaultCallOptions.forOperation(bound.method(), bound.callOptions());
        var builder =
                HttpRequest.newBuilder(bound.uri()).timeout(Duration.ofMillis(options.timeoutMs()));
        bound.headers()
                .forEach((name, values) -> values.forEach(value -> builder.header(name, value)));
        if (bound.body() != null) {
            builder.header("Content-Type", "application/json");
        }
        HttpRequest request =
                builder.method(
                                bound.method(),
                                bound.body() == null
                                        ? HttpRequest.BodyPublishers.noBody()
                                        : HttpRequest.BodyPublishers.ofString(bound.body()))
                        .build();
        return downstreamCircuitBreaker.execute(sourceId, () -> sendWithRetry(bound, request, options));
    }

    private DownstreamResult sendWithRetry(
            BoundHttpRequest bound,
            HttpRequest request,
            DownstreamCallOptions options) {
        if (options.retryCount() == 0) {
            return send(bound, request);
        }
        IntervalFunction backoff =
                options.retryBackoffMs() == 0
                        ? attempt -> 0L
                        : IntervalFunction.ofExponentialBackoff(options.retryBackoffMs(), 2);
        RetryConfig retryConfig =
                RetryConfig.<DownstreamResult>custom()
                        .maxAttempts(options.retryCount() + 1)
                        .intervalFunction(backoff)
                        .retryOnResult(
                                result ->
                                        result.error()
                                                && result.failure().retryable()
                                                && result.failure().code()
                                                        != DownstreamFailureCodeEnum
                                                                .DOWNSTREAM_RATE_LIMITED)
                        .build();
        // 由调用线程等待退避，保留中断语义，无需为重试引入另一组执行线程。
        Retry.AsyncContext<DownstreamResult> retry =
                Retry.of("downstream-http", retryConfig).asyncContext();
        while (true) {
            DownstreamResult result = send(bound, request);
            long waitMs = retry.onResult(result);
            if (waitMs < 0) {
                retry.onComplete();
                return result;
            }
            log.debug(
                    "Retrying downstream HTTP request: code={}, status={}, waitMs={}",
                    result.failure().code(),
                    result.httpStatus(),
                    waitMs);
            try {
                Thread.sleep(waitMs);
            } catch (InterruptedException interrupted) {
                return interruptedRequest();
            }
        }
    }

    private DownstreamResult send(
            BoundHttpRequest bound, HttpRequest request) {
        long timeoutMs = request.timeout().orElseThrow().toMillis();
        boolean retryableMethod = DownstreamCallOptions.isRetryableMethod(bound.method());
        HttpResponse.BodyHandler<ResponseBody> bodyHandler =
                info -> {
                    int status = info.statusCode();
                    // 仅在已发布 JSON body 的工具收到 Problem Details 时读取可选的字段定位信息。
                    boolean retainBody =
                            status < 300
                                    || (bound.invalidFields() != null
                                            && DownstreamFailureCodeEnum.forHttpStatus(status)
                                                    == DownstreamFailureCodeEnum
                                                            .DOWNSTREAM_INVALID_INPUT
                                            && info.headers()
                                                    .firstValue("Content-Type")
                                                    .orElse("")
                                                    .split(";", 2)[0]
                                                    .trim()
                                                    .equalsIgnoreCase("application/problem+json"));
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
            List<String> invalidFields =
                    bound.invalidFields() != null && !body.truncated() && body.bytes().length > 0
                            ? bound.invalidFields().apply(body.bytes())
                            : List.of();
            boolean retryable =
                    retryableMethod
                            && (status == 429 || status == 500 || status >= 502 && status <= 504);
            Long retryAfter =
                    status == 429 || status == 503
                            ? response.headers()
                                    .firstValue("Retry-After")
                                    .map(HttpDownstreamGateway::retryAfterSeconds)
                                    .orElse(null)
                            : null;
            return new DownstreamResult(
                    null,
                    status,
                    new DownstreamFailure(
                            DownstreamFailureCodeEnum.forHttpStatus(status),
                            retryable,
                            null,
                            retryAfter,
                            invalidFields));
        } catch (ExecutionException | TimeoutException failure) {
            pending.cancel(true);
            Throwable failureCause = NestedExceptionUtils.getMostSpecificCause(failure);
            log.warn(
                    "Downstream request failed: cause={}, timeoutMs={}",
                    failureCause.getClass().getSimpleName(),
                    timeoutMs);
            DownstreamFailureCodeEnum code = requestFailureCode(failure);
            boolean timedOut = code == DownstreamFailureCodeEnum.DOWNSTREAM_TIMEOUT;
            boolean retryable =
                    retryableMethod
                            && (timedOut
                                    || code
                                            == DownstreamFailureCodeEnum
                                                    .DOWNSTREAM_CONNECTION_FAILED);
            return new DownstreamResult(
                    null,
                    null,
                    new DownstreamFailure(
                            code, retryable, timedOut ? timeoutMs : null, null, List.of()));
        } catch (InterruptedException interrupted) {
            pending.cancel(true);
            return interruptedRequest();
        }
    }

    private static DownstreamResult interruptedRequest() {
        Thread.currentThread().interrupt();
        log.warn("Downstream request interrupted");
        return new DownstreamResult(
                null,
                null,
                new DownstreamFailure(
                        DownstreamFailureCodeEnum.DOWNSTREAM_INTERRUPTED,
                        false,
                        null,
                        null,
                        List.of()));
    }

    private static DownstreamFailureCodeEnum requestFailureCode(Throwable failure) {
        for (Throwable cause = failure;
                cause != null && cause.getCause() != cause;
                cause = cause.getCause()) {
            if (cause instanceof TimeoutException || cause instanceof HttpTimeoutException) {
                return DownstreamFailureCodeEnum.DOWNSTREAM_TIMEOUT;
            }
            if (cause instanceof ConnectException
                    || cause instanceof UnknownHostException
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
            long retryAt =
                    ZonedDateTime.parse(header, DateTimeFormatter.RFC_1123_DATE_TIME)
                            .toEpochSecond();
            return Math.max(0L, retryAt - Instant.now().getEpochSecond());
        } catch (NumberFormatException | DateTimeParseException ignored) {
            return null;
        }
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
