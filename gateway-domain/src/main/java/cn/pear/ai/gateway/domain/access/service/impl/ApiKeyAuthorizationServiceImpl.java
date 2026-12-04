package cn.pear.ai.gateway.domain.access.service.impl;

import cn.pear.ai.gateway.domain.access.adapter.repository.ApiKeyRepository;
import cn.pear.ai.gateway.domain.access.model.valobj.ApiKeyFormat;
import cn.pear.ai.gateway.domain.access.model.valobj.ApiKeyGrant;
import cn.pear.ai.gateway.domain.access.model.valobj.ApiKeySummary;
import cn.pear.ai.gateway.domain.access.model.valobj.IssuedApiKey;
import cn.pear.ai.gateway.domain.access.service.ApiKeyAuthorizationService;
import cn.pear.ai.gateway.domain.support.constant.BizErrorCodeEnum;
import cn.pear.ai.gateway.domain.support.exception.BizException;

import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.List;

/**
 * 生成客户端 Key，按当前状态、有效期和网关授权校验每个请求。
 *
 * @author LTWind
 * @date 2026/12/01
 */
@Service
public class ApiKeyAuthorizationServiceImpl implements ApiKeyAuthorizationService {
    private final ApiKeyRepository apiKeyRepository;
    private final SecureRandom random = new SecureRandom();

    public ApiKeyAuthorizationServiceImpl(ApiKeyRepository apiKeyRepository) {
        this.apiKeyRepository = apiKeyRepository;
    }

    @Override
    public ApiKeyGrant authorize(String bearer, String gateway) {
        if (bearer == null || !bearer.regionMatches(true, 0, "Bearer ", 0, 7)) {
            throw new BizException(BizErrorCodeEnum.UNAUTHENTICATED);
        }
        return requireAuthorized(apiKeyRepository.authorize(digest(bearer.substring(7)), gateway,
                LocalDateTime.now(ZoneOffset.UTC)).orElseThrow(() -> new BizException(BizErrorCodeEnum.UNAUTHENTICATED)));
    }

    @Override
    public void requireCurrentGrant(long userId, long keyId, String gateway) {
        ApiKeyGrant grant = apiKeyRepository.currentGrant(userId, keyId, gateway, LocalDateTime.now(ZoneOffset.UTC))
                .orElseThrow(() -> new BizException(BizErrorCodeEnum.UNAUTHENTICATED, userId, keyId));
        requireAuthorized(grant);
    }

    private ApiKeyGrant requireAuthorized(ApiKeyGrant grant) {
        if (grant.gatewayName() == null) {
            // 查询已确认凭据有效，但未关联到可访问的目标网关。保留用户和 Key ID 供审计。
            throw new BizException(BizErrorCodeEnum.FORBIDDEN, grant.userId(), grant.keyId());
        }
        return grant;
    }

    @Override
    public IssuedApiKey issue(long userId, String name, List<String> ownedGateways, LocalDateTime expiry,
            Long rateLimitPerHour) {
        byte[] randomBytes = new byte[ApiKeyFormat.RANDOM_BYTES];
        random.nextBytes(randomBytes);
        String apiKey = ApiKeyFormat.PREFIX + Base64.getUrlEncoder().withoutPadding().encodeToString(randomBytes);
        long keyId =
                apiKeyRepository.createKey(
                        userId, name, digest(apiKey), apiKey.substring(0, 12), expiry, ownedGateways, rateLimitPerHour);
        return new IssuedApiKey(keyId, apiKey);
    }

    @Override
    public void setKeyRateLimit(long userId, long keyId, Long rateLimitPerHour) {
        if (!apiKeyRepository.setRateLimit(userId, keyId, rateLimitPerHour)) {
            throw new BizException(BizErrorCodeEnum.FORBIDDEN);
        }
    }

    @Override
    public void replaceScope(long userId, long keyId, List<String> gateways) {
        if (!apiKeyRepository.replaceScope(userId, keyId, gateways)) {
            throw new BizException(BizErrorCodeEnum.FORBIDDEN);
        }
    }

    @Override
    public List<String> scope(long userId, long keyId) {
        return apiKeyRepository
                .scope(userId, keyId)
                .orElseThrow(() -> new BizException(BizErrorCodeEnum.FORBIDDEN));
    }

    @Override
    public void deleteKey(long userId, long keyId) {
        if (!apiKeyRepository.deleteKey(userId, keyId)) {
            throw new BizException(BizErrorCodeEnum.FORBIDDEN);
        }
    }

    @Override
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
