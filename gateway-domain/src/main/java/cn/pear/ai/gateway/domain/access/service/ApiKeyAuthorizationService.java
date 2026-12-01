package cn.pear.ai.gateway.domain.access.service;

import static cn.pear.ai.gateway.domain.support.constant.BizErrorCodeEnum.FORBIDDEN;
import static cn.pear.ai.gateway.domain.support.constant.BizErrorCodeEnum.UNAUTHENTICATED;

import cn.pear.ai.gateway.domain.access.adapter.repository.ApiKeyRepository;
import cn.pear.ai.gateway.domain.access.model.valobj.ApiKeyFormat;
import cn.pear.ai.gateway.domain.access.model.valobj.ApiKeyGrant;
import cn.pear.ai.gateway.domain.access.model.valobj.ApiKeySummary;
import cn.pear.ai.gateway.domain.access.model.valobj.IssuedApiKey;
import cn.pear.ai.gateway.domain.support.exception.BizException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.List;

public class ApiKeyAuthorizationService {
    private final ApiKeyRepository apiKeyRepository;

    public ApiKeyAuthorizationService(ApiKeyRepository apiKeyRepository) {
        this.apiKeyRepository = apiKeyRepository;
    }

    private final SecureRandom random = new SecureRandom();

    public ApiKeyGrant authorize(String bearer, String gateway) {
        if (bearer == null || !bearer.regionMatches(true, 0, "Bearer ", 0, 7)) {
            throw new BizException(UNAUTHENTICATED);
        }
        // 用 Key 摘要和当前 UTC 时间查库，让撤销、到期和授权变更在下一次请求时生效。
        var grant =
                apiKeyRepository
                        .authorize(
                                digest(bearer.substring(7)),
                                gateway,
                                LocalDateTime.now(ZoneOffset.UTC))
                        .orElseThrow(() -> new BizException(UNAUTHENTICATED));
        if (grant.gatewayName() == null) {
            // 查询已确认凭据有效，但未关联到可访问的目标网关。保留用户和 Key ID 供审计。
            throw new BizException(FORBIDDEN, grant.userId(), grant.keyId());
        }
        return grant;
    }

    public IssuedApiKey createKey(
            long userId,
            String name,
            List<String> gateways,
            LocalDateTime expiry,
            Long rateLimitPerHour) {
        byte[] randomBytes = new byte[ApiKeyFormat.RANDOM_BYTES];
        random.nextBytes(randomBytes);
        String apiKey =
                ApiKeyFormat.PREFIX
                        + Base64.getUrlEncoder().withoutPadding().encodeToString(randomBytes);
        long keyId =
                apiKeyRepository.createKey(
                        userId,
                        name,
                        digest(apiKey),
                        apiKey.substring(0, 12),
                        expiry,
                        gateways,
                        rateLimitPerHour);
        return new IssuedApiKey(keyId, apiKey);
    }

    public void setKeyRateLimit(long userId, long keyId, Long rateLimitPerHour) {
        if (!apiKeyRepository.setRateLimit(userId, keyId, rateLimitPerHour)) {
            throw new BizException(FORBIDDEN);
        }
    }

    public void replaceScope(long userId, long keyId, List<String> gateways) {
        if (!apiKeyRepository.replaceScope(userId, keyId, gateways)) {
            throw new BizException(FORBIDDEN);
        }
    }

    public List<String> scope(long userId, long keyId) {
        return apiKeyRepository.scope(userId, keyId).orElseThrow(() -> new BizException(FORBIDDEN));
    }

    public void revoke(long userId, long keyId) {
        if (!apiKeyRepository.revoke(userId, keyId)) {
            throw new BizException(FORBIDDEN);
        }
    }

    public List<ApiKeySummary> keys(long userId) {
        return apiKeyRepository.keys(userId);
    }

    private static byte[] digest(String raw) {
        try {
            return MessageDigest.getInstance("SHA-256")
                    .digest(raw.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException failure) {
            throw new IllegalStateException(failure);
        }
    }
}
