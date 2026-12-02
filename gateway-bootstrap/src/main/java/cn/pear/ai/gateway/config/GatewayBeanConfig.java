package cn.pear.ai.gateway.config;

import cn.pear.ai.gateway.domain.access.adapter.port.PasswordHashPort;
import cn.pear.ai.gateway.domain.access.adapter.repository.AccountRepository;
import cn.pear.ai.gateway.domain.access.adapter.repository.ApiKeyRepository;
import cn.pear.ai.gateway.domain.access.adapter.repository.GatewayRepository;
import cn.pear.ai.gateway.domain.access.model.valobj.ApiKeyFormat;
import cn.pear.ai.gateway.domain.access.service.AccountAuthenticationService;
import cn.pear.ai.gateway.domain.access.service.ApiKeyAuthorizationService;
import cn.pear.ai.gateway.domain.access.service.impl.ApiKeyAuthorizationServiceImpl;
import cn.pear.ai.gateway.domain.access.service.GatewayManagementService;
import cn.pear.ai.gateway.domain.mcp.adapter.port.McpSyncClient;
import cn.pear.ai.gateway.domain.mcp.adapter.repository.McpSessionRepository;
import cn.pear.ai.gateway.domain.mcp.service.McpClientService;
import cn.pear.ai.gateway.domain.mcp.service.McpSessionService;
import cn.pear.ai.gateway.domain.mcp.service.impl.McpClientServiceImpl;
import cn.pear.ai.gateway.domain.mcp.service.impl.McpSessionServiceImpl;
import cn.pear.ai.gateway.domain.protocol.adapter.port.OpenApiDocumentReader;
import cn.pear.ai.gateway.domain.protocol.adapter.port.SchemaValidationPort;
import cn.pear.ai.gateway.domain.protocol.adapter.port.ToolRequestMapper;
import cn.pear.ai.gateway.domain.protocol.adapter.repository.ApiSourceRepository;
import cn.pear.ai.gateway.domain.protocol.adapter.repository.ToolExecutionRepository;
import cn.pear.ai.gateway.domain.protocol.adapter.repository.ToolRepository;
import cn.pear.ai.gateway.domain.protocol.service.OpenApiMappingService;
import cn.pear.ai.gateway.domain.protocol.service.ToolBindingService;
import cn.pear.ai.gateway.domain.protocol.service.ToolManagementService;
import cn.pear.ai.gateway.domain.protocol.service.ToolPublicationService;
import cn.pear.ai.gateway.domain.protocol.service.impl.ToolBindingServiceImpl;
import cn.pear.ai.gateway.domain.support.adapter.port.ChatModel;
import cn.pear.ai.gateway.domain.support.adapter.port.ToolCallQuotaGateway;
import cn.pear.ai.gateway.domain.support.adapter.repository.ToolCallLogRepository;
import cn.pear.ai.gateway.domain.support.model.valobj.ToolCallQuotaDefaults;
import cn.pear.ai.gateway.domain.support.policy.ToolCallAuditPolicy;
import cn.pear.ai.gateway.domain.support.service.ChatModelService;
import cn.pear.ai.gateway.domain.support.service.ToolCallAuditService;
import cn.pear.ai.gateway.domain.support.service.ToolCallQuotaService;
import cn.pear.ai.gateway.domain.support.service.impl.ChatModelServiceImpl;
import cn.pear.ai.gateway.domain.support.service.impl.ToolCallAuditServiceImpl;
import cn.pear.ai.gateway.domain.support.service.impl.ToolCallQuotaServiceImpl;
import cn.pear.ai.gateway.infrastructure.config.support.AuditProperties;
import cn.pear.ai.gateway.infrastructure.config.support.DownstreamProperties;
import cn.pear.ai.gateway.infrastructure.config.support.RateLimitProperties;
import cn.pear.ai.gateway.infrastructure.gateway.protocol.SwaggerOpenApiGateway;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** 组装领域服务及依赖部署配置的策略。 */
@Configuration(proxyBeanMethods = false)
public class GatewayBeanConfig {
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
        return new ApiKeyAuthorizationServiceImpl(apiKeyRepository);
    }

    @Bean
    McpClientService mcpClientService(McpSyncClient mcpSyncClient) {
        return new McpClientServiceImpl(mcpSyncClient);
    }

    @Bean
    ChatModelService chatModelService(ChatModel chatModel) {
        return new ChatModelServiceImpl(chatModel);
    }

    @Bean
    McpSessionService mcpSessionService(McpSessionRepository mcpSessionRepository) {
        return new McpSessionServiceImpl(mcpSessionRepository);
    }

    @Bean
    OpenApiDocumentReader openApiDocumentReader(DownstreamProperties downstreamProperties) {
        return new SwaggerOpenApiGateway(downstreamProperties.baseUrl());
    }

    @Bean
    OpenApiMappingService openApiMappingService(
            OpenApiDocumentReader openApiDocumentReader, SchemaValidationPort schemaValidationPort) {
        return new OpenApiMappingService(openApiDocumentReader, schemaValidationPort);
    }

    @Bean
    ToolPublicationService toolPublicationService(ApiSourceRepository apiSourceRepository) {
        return new ToolPublicationService(apiSourceRepository);
    }

    @Bean
    ToolManagementService toolManagementService(
            OpenApiDocumentReader openApiDocumentReader,
            ToolRepository toolRepository,
            ApiSourceRepository apiSourceRepository) {
        return new ToolManagementService(openApiDocumentReader, toolRepository, apiSourceRepository);
    }

    @Bean
    ToolBindingService toolBindingService(ToolExecutionRepository toolExecutionRepository, ToolRequestMapper toolRequestMapper) {
        return new ToolBindingServiceImpl(toolExecutionRepository, toolRequestMapper);
    }

    @Bean
    ToolCallQuotaService toolCallQuotaService(ToolCallQuotaGateway toolCallQuotaGateway) {
        return new ToolCallQuotaServiceImpl(toolCallQuotaGateway);
    }

    @Bean
    ToolCallAuditService toolCallAuditService(
            ToolCallLogRepository toolCallLogRepository, ToolCallAuditPolicy toolCallAuditPolicy) {
        return new ToolCallAuditServiceImpl(toolCallLogRepository, toolCallAuditPolicy);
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
