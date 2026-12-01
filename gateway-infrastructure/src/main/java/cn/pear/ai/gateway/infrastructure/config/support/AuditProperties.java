package cn.pear.ai.gateway.infrastructure.config.support;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * 定义调用审计的可选内容采集配置。
 *
 * @author LTWind
 * @date 2026/11/26
 */
@ConfigurationProperties("gateway.audit")
public record AuditProperties(@DefaultValue("false") boolean capturePayload) {}
