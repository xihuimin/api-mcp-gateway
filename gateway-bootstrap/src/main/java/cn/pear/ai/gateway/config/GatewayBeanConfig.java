package cn.pear.ai.gateway.config;

import cn.pear.ai.gateway.domain.access.model.valobj.ApiKeyFormat;
import cn.pear.ai.gateway.domain.protocol.adapter.port.OpenApiDocumentReader;
import cn.pear.ai.gateway.domain.support.model.valobj.ToolCallQuotaDefaults;
import cn.pear.ai.gateway.domain.support.policy.ToolCallAuditPolicy;
import cn.pear.ai.gateway.infrastructure.config.support.AuditProperties;
import cn.pear.ai.gateway.infrastructure.config.support.DownstreamProperties;
import cn.pear.ai.gateway.infrastructure.config.support.RateLimitProperties;
import cn.pear.ai.gateway.infrastructure.gateway.protocol.SwaggerOpenApiGateway;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** 装配依赖部署参数的 OpenAPI 文档读取器、默认额度和审计策略。 */
@Configuration(proxyBeanMethods = false)
public class GatewayBeanConfig {
    @Bean
    OpenApiDocumentReader openApiDocumentReader(DownstreamProperties downstreamProperties) {
        return new SwaggerOpenApiGateway(downstreamProperties.baseUrl());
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
