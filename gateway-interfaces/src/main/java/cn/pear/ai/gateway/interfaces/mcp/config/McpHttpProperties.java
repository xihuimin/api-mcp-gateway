package cn.pear.ai.gateway.interfaces.mcp.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * MCP 服务端接收 HTTP 请求时使用的来源配置。
 *
 * @param allowedOrigins 以逗号分隔的可信 Origin
 * @author LTWind
 * @date 2026/11/26
 */
@ConfigurationProperties("gateway.mcp")
public record McpHttpProperties(@DefaultValue("") String allowedOrigins) {}
