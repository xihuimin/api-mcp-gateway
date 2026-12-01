package cn.pear.ai.gateway;

import cn.pear.ai.gateway.config.BootstrapAccountProperties;
import cn.pear.ai.gateway.domain.access.adapter.port.PasswordHashPort;
import cn.pear.ai.gateway.domain.access.adapter.repository.AccountRepository;
import cn.pear.ai.gateway.domain.access.adapter.repository.ApiKeyRepository;
import cn.pear.ai.gateway.domain.access.adapter.repository.GatewayRepository;
import cn.pear.ai.gateway.domain.access.model.valobj.ApiKeyFormat;
import cn.pear.ai.gateway.domain.access.service.AccountAuthenticationService;
import cn.pear.ai.gateway.domain.access.service.ApiKeyAuthorizationService;
import cn.pear.ai.gateway.domain.access.service.GatewayManagementService;
import cn.pear.ai.gateway.domain.mcp.adapter.port.McpToolCallPort;
import cn.pear.ai.gateway.domain.mcp.adapter.repository.McpSessionRepository;
import cn.pear.ai.gateway.domain.mcp.adapter.repository.McpToolCatalog;
import cn.pear.ai.gateway.domain.mcp.service.McpMessageService;
import cn.pear.ai.gateway.domain.mcp.service.McpSessionService;
import cn.pear.ai.gateway.domain.protocol.adapter.port.SchemaValidationPort;
import cn.pear.ai.gateway.domain.protocol.service.OpenApiMappingService;
import cn.pear.ai.gateway.domain.support.model.valobj.ToolCallQuotaDefaults;
import cn.pear.ai.gateway.domain.support.policy.ToolCallAuditPolicy;
import cn.pear.ai.gateway.infrastructure.config.mcp.McpTransportProperties;
import cn.pear.ai.gateway.infrastructure.config.support.AuditProperties;
import cn.pear.ai.gateway.infrastructure.config.support.ChatProperties;
import cn.pear.ai.gateway.infrastructure.config.support.CircuitBreakerProperties;
import cn.pear.ai.gateway.infrastructure.config.support.DownstreamProperties;
import cn.pear.ai.gateway.infrastructure.config.support.OpenApiImportProperties;
import cn.pear.ai.gateway.infrastructure.config.support.RateLimitProperties;
import cn.pear.ai.gateway.interfaces.mcp.config.McpHttpProperties;

import com.fasterxml.jackson.databind.ObjectMapper;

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

    @Bean
    AccountAuthenticationService accountAuthenticationService(
            AccountRepository accountRepository, PasswordHashPort passwordHashPort) {
        return new AccountAuthenticationService(accountRepository, passwordHashPort);
    }

    @Bean
    GatewayManagementService gatewayManagementService(GatewayRepository gatewayRepository) {
        return new GatewayManagementService(gatewayRepository);
    }

    @Bean
    ApiKeyAuthorizationService apiKeyAuthorizationService(ApiKeyRepository apiKeyRepository) {
        return new ApiKeyAuthorizationService(apiKeyRepository);
    }

    @Bean
    McpSessionService mcpSessionService(McpSessionRepository mcpSessionRepository) {
        return new McpSessionService(mcpSessionRepository);
    }

    @Bean
    OpenApiMappingService openApiMappingService(SchemaValidationPort schemas) {
        return new OpenApiMappingService(schemas);
    }

    @Bean
    McpMessageService mcpMessageService(
            McpSessionService sessions,
            McpToolCatalog catalog,
            McpToolCallPort calls,
            ObjectMapper json) {
        return new McpMessageService(
                sessions, catalog, calls, fields -> json.valueToTree(fields).toString());
    }

    public static void main(String[] args) {
        SpringApplication.run(GatewayApplication.class, args);
    }

    @Bean
    ToolCallQuotaDefaults toolCallQuotaDefaults(RateLimitProperties rateLimitProperties) {
        return new ToolCallQuotaDefaults(rateLimitProperties.keyPerHour());
    }

    @Bean
    ToolCallAuditPolicy toolCallAuditPolicy(AuditProperties auditProperties) {
        return new ToolCallAuditPolicy(auditProperties.capturePayload(), ApiKeyFormat::appearsIn);
    }
}
