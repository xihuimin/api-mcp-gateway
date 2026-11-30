package cn.pear.ai.gateway;

import cn.pear.ai.gateway.config.BootstrapAccountProperties;
import cn.pear.ai.gateway.domain.model.access.ToolCallQuotaDefaults;
import cn.pear.ai.gateway.domain.model.tool.ToolCallAuditPolicy;
import cn.pear.ai.gateway.infrastructure.config.AuditProperties;
import cn.pear.ai.gateway.infrastructure.config.ChatProperties;
import cn.pear.ai.gateway.infrastructure.config.CircuitBreakerProperties;
import cn.pear.ai.gateway.infrastructure.config.McpTransportProperties;
import cn.pear.ai.gateway.infrastructure.config.OpenApiImportProperties;
import cn.pear.ai.gateway.infrastructure.config.RateLimitProperties;
import cn.pear.ai.gateway.infrastructure.config.DownstreamProperties;
import cn.pear.ai.gateway.interfaces.mcp.config.McpHttpProperties;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;

/**
 * 网关的启动入口，位于根包以便 Spring 扫描各模块的组件。
 *
 * @author LTWind
 * @date 2026/11/20
 */
@MapperScan("cn.pear.ai.gateway.infrastructure.persistence.mapper")
@EnableConfigurationProperties({
    DownstreamProperties.class,
    McpHttpProperties.class,
    McpTransportProperties.class,
    RateLimitProperties.class,
    CircuitBreakerProperties.class,
    ChatProperties.class,
    BootstrapAccountProperties.class,
    AuditProperties.class,
    OpenApiImportProperties.class
})
@SpringBootApplication
public class GatewayApplication {

    public static void main(String[] args) {
        SpringApplication.run(GatewayApplication.class, args);
    }

    @Bean
    ToolCallQuotaDefaults toolCallQuotaDefaults(RateLimitProperties rateLimitProperties) {
        return new ToolCallQuotaDefaults(rateLimitProperties.keyPerHour());
    }

    @Bean
    ToolCallAuditPolicy toolCallAuditPolicy(AuditProperties auditProperties) {
        return new ToolCallAuditPolicy(auditProperties.capturePayload());
    }
}
