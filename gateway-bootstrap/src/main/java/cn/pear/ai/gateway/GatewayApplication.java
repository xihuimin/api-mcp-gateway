package cn.pear.ai.gateway;

import cn.pear.ai.gateway.config.BootstrapAccountProperties;
import cn.pear.ai.gateway.infrastructure.config.mcp.McpTransportProperties;
import cn.pear.ai.gateway.infrastructure.config.support.AuditProperties;
import cn.pear.ai.gateway.infrastructure.config.support.ChatProperties;
import cn.pear.ai.gateway.infrastructure.config.support.CircuitBreakerProperties;
import cn.pear.ai.gateway.infrastructure.config.support.DownstreamProperties;
import cn.pear.ai.gateway.infrastructure.config.support.OpenApiImportProperties;
import cn.pear.ai.gateway.infrastructure.config.support.RateLimitProperties;
import cn.pear.ai.gateway.interfaces.mcp.config.McpHttpProperties;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

/**
 * 网关的启动入口，位于根包以便 Spring 扫描各模块的组件。
 *
 * @author LTWind
 * @date 2026/11/20
 */
@MapperScan("cn.pear.ai.gateway.infrastructure.dao.mapper")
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
}
