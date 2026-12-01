package cn.pear.ai.gateway.infrastructure.config.mcp;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * MCP 客户端和 Redis 会话仓储使用的传输配置。
 *
 * @param endpoint 客户端访问的 MCP 路径前缀
 * @param sessionTtl Redis 会话的固定有效期
 * @author LTWind
 * @date 2026/11/26
 */
@ConfigurationProperties("gateway.mcp")
public record McpTransportProperties(
        @DefaultValue("/mcp") String endpoint,
        @DefaultValue("30m") String sessionTtl) {}
