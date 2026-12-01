package cn.pear.ai.gateway.infrastructure.config.support;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

/**
 * 配置 URL 导入可额外访问的确切 IP 地址。
 *
 * @author LTWind
 * @date 2026/11/26
 */
@ConfigurationProperties("gateway.openapi-import")
public record OpenApiImportProperties(List<String> allowedAddresses) {
    public OpenApiImportProperties {
        allowedAddresses = allowedAddresses == null ? List.of() : List.copyOf(allowedAddresses);
    }
}
