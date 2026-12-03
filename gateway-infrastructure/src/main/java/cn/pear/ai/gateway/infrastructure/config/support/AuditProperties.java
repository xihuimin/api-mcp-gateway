package cn.pear.ai.gateway.infrastructure.config.support;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * 定义调用审计的可选内容采集配置。
 * false：只记录调用状态、工具 ID、错误码等元数据。
 * true：成功或失败的调用还会记录脱敏后的请求参数。成功调用还会记录响应文本的字符数，响应正文不会写入日志。
 *
 * @author LTWind
 * @date 2026/11/26
 */
@ConfigurationProperties("gateway.audit")
public record AuditProperties(@DefaultValue("false") boolean capturePayload) {}
