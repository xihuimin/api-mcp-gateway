package cn.pear.ai.gateway.infrastructure.gateway.support;

import static cn.pear.ai.gateway.domain.support.constant.BizErrorCodeEnum.INVALID_SPECIFICATION;

import cn.pear.ai.gateway.domain.support.adapter.port.OpenApiSourceGateway;
import cn.pear.ai.gateway.domain.support.exception.BizException;
import cn.pear.ai.gateway.infrastructure.config.support.OpenApiImportProperties;

import jakarta.annotation.PreDestroy;

import org.apache.hc.client5.http.SystemDefaultDnsResolver;
import org.apache.hc.client5.http.classic.methods.HttpGet;
import org.apache.hc.client5.http.config.ConnectionConfig;
import org.apache.hc.client5.http.config.RequestConfig;
import org.apache.hc.client5.http.impl.classic.CloseableHttpClient;
import org.apache.hc.client5.http.impl.classic.HttpClients;
import org.apache.hc.client5.http.impl.io.PoolingHttpClientConnectionManagerBuilder;
import org.apache.hc.core5.http.ClassicHttpResponse;
import org.apache.hc.core5.io.CloseMode;
import org.apache.hc.core5.net.InetAddressUtils;
import org.apache.hc.core5.util.Timeout;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.InetAddress;
import java.net.URI;
import java.net.UnknownHostException;
import java.util.Set;
import java.util.stream.Collectors;

/** 从公网或部署配置显式放行的 HTTP(S) 地址读取规范原文。 */
@Component
public class HttpOpenApiSourceGateway implements OpenApiSourceGateway {
    private static final int MAX_BYTES = 4 * 1024 * 1024;
    private final CloseableHttpClient client;

    public HttpOpenApiSourceGateway(OpenApiImportProperties openApiImportProperties) {
        Set<InetAddress> allowedAddresses = openApiImportProperties.allowedAddresses().stream()
                .map(HttpOpenApiSourceGateway::parseAllowedAddress)
                .collect(Collectors.toUnmodifiableSet());
        client = HttpClients.custom()
                    .setConnectionManager(
                            PoolingHttpClientConnectionManagerBuilder.create()
                                    .setDnsResolver(new ImportDnsResolver(allowedAddresses))
                                    .setDefaultConnectionConfig(
                                            ConnectionConfig.custom()
                                                    .setConnectTimeout(Timeout.ofSeconds(5))
                                                    .build())
                                    .build())
                    .setDefaultRequestConfig(
                            RequestConfig.custom()
                                    .setConnectionRequestTimeout(Timeout.ofSeconds(5))
                                    .setResponseTimeout(Timeout.ofSeconds(10))
                                    .build())
                    .disableRedirectHandling()
                    .disableAutomaticRetries()
                    .disableCookieManagement()
                    .build();
    }

    @Override
    public byte[] fetch(String url) {
        HttpGet request = new HttpGet(documentUri(url));
        request.setHeader("Accept", "application/json, application/yaml, */*;q=0.1");
        try (var response = client.executeOpen(null, request, null)) {
            try {
                return readSpecification(response);
            } catch (IOException | RuntimeException failure) {
                request.cancel();
                throw failure;
            }
        } catch (NonPublicAddressException e) {
            throw new BizException(
                    INVALID_SPECIFICATION,
                    "OpenAPI document URL must resolve to a public or explicitly allowed address", e);
        } catch (IOException e) {
            throw new BizException(INVALID_SPECIFICATION, "Could not fetch the OpenAPI document", e);
        }
    }

    private static URI documentUri(String url) {
        String message = "Expected an HTTP(S) document URL without credentials or fragment";
        URI uri;
        try {
            uri = URI.create(url);
        } catch (IllegalArgumentException e) {
            throw new BizException(INVALID_SPECIFICATION, message, e);
        }
        if (uri.getHost() == null
                || !("http".equalsIgnoreCase(uri.getScheme()) || "https".equalsIgnoreCase(uri.getScheme()))
                || uri.getRawUserInfo() != null
                || uri.getRawFragment() != null
                || uri.getPort() == 0
                || uri.getPort() > 65535) {
            throw new BizException(INVALID_SPECIFICATION, message);
        }
        return uri;
    }

    static byte[] readSpecification(ClassicHttpResponse response) throws IOException {
        int status = response.getCode();
        if (status < 200 || status >= 300) {
            throw new BizException(INVALID_SPECIFICATION, "OpenAPI document URL returned HTTP " + status);
        }
        var entity = response.getEntity();
        if (entity == null) {
            throw new BizException(INVALID_SPECIFICATION, "OpenAPI document is empty");
        }
        if (entity.getContentLength() > MAX_BYTES) {
            throw new BizException(INVALID_SPECIFICATION, "OpenAPI document exceeds 4 MiB");
        }
        byte[] bytes = entity.getContent().readNBytes(MAX_BYTES + 1);
        if (bytes.length > MAX_BYTES) {
            throw new BizException(INVALID_SPECIFICATION, "OpenAPI document exceeds 4 MiB");
        }
        if (bytes.length == 0) {
            throw new BizException(INVALID_SPECIFICATION, "OpenAPI document is empty");
        }
        return bytes;
    }

    @PreDestroy
    void close() {
        client.close(CloseMode.GRACEFUL);
    }

    private static InetAddress parseAllowedAddress(String value) {
        String address = value.strip();
        String message = "OpenAPI import allowed-addresses must contain exact IPv4 or IPv6 addresses";
        if (address.contains("%")
                || !(InetAddressUtils.isIPv4Address(address) || InetAddressUtils.isIPv6Address(address))) {
            throw new IllegalArgumentException(message);
        }
        try {
            return InetAddress.getByName(address);
        } catch (UnknownHostException invalid) {
            throw new IllegalArgumentException(message);
        }
    }

    private static class ImportDnsResolver extends SystemDefaultDnsResolver {
        private final Set<InetAddress> allowedAddresses;

        private ImportDnsResolver(Set<InetAddress> allowedAddresses) {
            this.allowedAddresses = allowedAddresses;
        }

        @Override
        public InetAddress[] resolve(String host) throws UnknownHostException {
            InetAddress[] addresses = super.resolve(host);
            // 连接使用同一批已检查的地址，避免客户端再次解析主机名。
            for (InetAddress address : addresses) {
                if (!isPublic(address) && !allowedAddresses.contains(address)) {
                    throw new NonPublicAddressException();
                }
            }
            return addresses;
        }

        private static boolean isPublic(InetAddress address) {
            if (address.isAnyLocalAddress() || address.isLoopbackAddress()
                    || address.isLinkLocalAddress() || address.isSiteLocalAddress()
                    || address.isMulticastAddress()) {
                return false;
            }
            byte[] bytes = address.getAddress();
            int firstOctet = Byte.toUnsignedInt(bytes[0]);
            int secondOctet = Byte.toUnsignedInt(bytes[1]);
            int thirdOctet = Byte.toUnsignedInt(bytes[2]);
            if (bytes.length == 4) {
                return switch (firstOctet) {
                    case 0 -> false; // 0.0.0.0/8
                    case 100 -> secondOctet < 64 || secondOctet > 127; // 100.64.0.0/10
                    case 192 -> secondOctet != 0 || (thirdOctet != 0 && thirdOctet != 2); // 192.0.0/24, 192.0.2/24
                    case 198 -> secondOctet != 18 && secondOctet != 19
                            && (secondOctet != 51 || thirdOctet != 100); // 198.18/15, 198.51.100/24
                    case 203 -> secondOctet != 0 || thirdOctet != 113; // 203.0.113/24
                    default -> firstOctet < 224;
                };
            }

            boolean globalUnicast = (firstOctet & 0xe0) == 0x20; // 2000::/3
            int firstHextet = (firstOctet << 8) | secondOctet;
            int secondHextet = (thirdOctet << 8) | Byte.toUnsignedInt(bytes[3]);
            boolean specialPurpose = firstHextet == 0x2001 && secondHextet < 0x0200; // 2001::/23
            boolean documentation = (firstHextet == 0x2001 && secondHextet == 0x0db8) // 2001:db8::/32
                    || (firstHextet == 0x3fff && secondHextet < 0x1000); // 3fff::/20
            boolean sixToFour = firstHextet == 0x2002; // 2002::/16
            return globalUnicast && !specialPurpose && !documentation && !sixToFour;
        }
    }

    private static class NonPublicAddressException extends UnknownHostException {}
}
