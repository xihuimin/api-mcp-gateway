package cn.pear.ai.gateway.infrastructure.config.support;

import cn.pear.ai.gateway.domain.support.model.valobj.DownstreamCallOptions;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.net.URI;
import java.time.Duration;

/**
 * 定义下游 HTTP 调用的配置。
 *
 * @param baseUrl 下游服务的 HTTP(S) 基础 URL，可包含路径前缀，作为导入规范未提供基础地址时的回退
 * @param timeout 含连接建立与响应读取的默认单次请求超时
 * @param retryCount GET、HEAD 调用的默认额外重试次数
 * @param retryBackoff 默认的首次重试等待时长，后续重试按指数退避
 *
 * @author LTWind
 * @date 2026/11/20
 */
@ConfigurationProperties("gateway.downstream")
public record DownstreamProperties(
        URI baseUrl,
        @DefaultValue("10s") Duration timeout,
        @DefaultValue("0") int retryCount,
        @DefaultValue("200ms") Duration retryBackoff) {

    public DownstreamProperties {
        if (baseUrl != null && !isValidBaseUrl(baseUrl)) {
            throw new IllegalArgumentException(
                    "Downstream base URL must be an HTTP(S) URL without credentials, query or fragment");
        }
        if (timeout == null || timeout.compareTo(Duration.ofMillis(1)) < 0
                || timeout.compareTo(Duration.ofMillis(Integer.MAX_VALUE)) > 0) {
            throw new IllegalArgumentException("Downstream timeout must fit a positive millisecond value");
        }
        if (retryBackoff == null || retryBackoff.isNegative()
                || retryBackoff.compareTo(Duration.ofMillis(Integer.MAX_VALUE)) > 0
                || !DownstreamCallOptions.isValidOverride(DownstreamCallOptions.RETRY_COUNT, retryCount)) {
            throw new IllegalArgumentException("Invalid downstream retry defaults");
        }
    }

    public DownstreamCallOptions callOptions() {
        return new DownstreamCallOptions((int) timeout.toMillis(), retryCount, (int) retryBackoff.toMillis());
    }

    public static boolean isValidBaseUrl(URI uri) {
        boolean http = "http".equalsIgnoreCase(uri.getScheme()) || "https".equalsIgnoreCase(uri.getScheme());
        return http
                && uri.getHost() != null
                && uri.getRawUserInfo() == null
                && uri.getRawQuery() == null
                && uri.getRawFragment() == null;
    }
}
