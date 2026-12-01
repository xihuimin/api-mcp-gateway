package cn.pear.ai.gateway.application.access.dto;

/**
 * 携带仅在创建时返回的明文凭据。
 *
 * @author LTWind
 * @date 2026/11/21
 */
public record CreatedApiKeyDTO(long id, String key) {}
