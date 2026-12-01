package cn.pear.ai.gateway.infrastructure.config.support;

import cn.pear.ai.gateway.infrastructure.config.mcp.McpClientEndpoint;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * AI 调试使用的模型服务和 MCP 服务地址。
 *
 * @author LTWind
 * @date 2026/11/26
 */
@ConfigurationProperties("gateway.ai")
public final class ChatProperties implements McpClientEndpoint {
    private final String baseUrl;
    private final String model;
    private final String apiKey;
    private final String mcpBaseUrl;

    public ChatProperties(
            @DefaultValue("https://api.openai.com/v1") String baseUrl,
            @DefaultValue("") String model,
            @DefaultValue("") String apiKey,
            @DefaultValue("") String mcpBaseUrl) {
        this.baseUrl = baseUrl;
        this.model = model;
        this.apiKey = apiKey;
        this.mcpBaseUrl = mcpBaseUrl;
    }

    public String getBaseUrl() {
        return baseUrl;
    }

    public String getModel() {
        return model;
    }

    public String getApiKey() {
        return apiKey;
    }

    public String getMcpBaseUrl() {
        return mcpBaseUrl;
    }
}
