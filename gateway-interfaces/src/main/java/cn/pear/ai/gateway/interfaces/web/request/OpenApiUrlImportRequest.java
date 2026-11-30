package cn.pear.ai.gateway.interfaces.web.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 指定需要抓取的 OpenAPI 规范地址。
 *
 * @author LTWind
 * @date 2026/11/26
 */
public record OpenApiUrlImportRequest(@NotBlank @Size(max = 4096) String url) {}
