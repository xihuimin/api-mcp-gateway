package cn.pear.ai.gateway.infrastructure.gateway.support.ai;

import cn.pear.ai.gateway.domain.support.constant.BizErrorCodeEnum;
import cn.pear.ai.gateway.domain.support.exception.BizException;
import cn.pear.ai.gateway.infrastructure.gateway.DebugHttpClient;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.springframework.stereotype.Component;

import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * 执行调试所需的 HTTP 请求并对外隐藏上游异常细节。
 *
 * @author LTWind
 * @date 2026/11/25
 */
@Component
public class ChatHttp implements DebugHttpClient {
    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    private final ObjectMapper objectMapper;

    ChatHttp(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public HttpResponse<String> send(HttpRequest request, BizErrorCodeEnum errorCode, String message) {
        var pending = client.sendAsync(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        try {
            return pending.get(request.timeout().orElseThrow().toMillis(), TimeUnit.MILLISECONDS);
        } catch (InterruptedException interrupted) {
            pending.cancel(true);
            Thread.currentThread().interrupt();
        } catch (ExecutionException | TimeoutException failed) {
            pending.cancel(true);
        }
        throw new BizException(errorCode, message);
    }

    public JsonNode jsonBody(String body, BizErrorCodeEnum errorCode, String message) {
        try {
            return objectMapper.readTree(body);
        } catch (JsonProcessingException invalid) {
            throw new BizException(errorCode, message);
        }
    }
}
