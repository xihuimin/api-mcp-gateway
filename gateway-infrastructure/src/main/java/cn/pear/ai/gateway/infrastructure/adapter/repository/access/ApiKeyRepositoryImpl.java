package cn.pear.ai.gateway.infrastructure.adapter.repository.access;

import cn.pear.ai.gateway.domain.access.adapter.repository.ApiKeyRepository;
import cn.pear.ai.gateway.domain.access.model.valobj.ApiKeyGrant;
import cn.pear.ai.gateway.domain.access.model.valobj.ApiKeySummary;
import cn.pear.ai.gateway.domain.support.constant.BizErrorCodeEnum;
import cn.pear.ai.gateway.domain.support.exception.BizException;
import cn.pear.ai.gateway.infrastructure.dao.mapper.access.UserApiKeyGatewayMapper;
import cn.pear.ai.gateway.infrastructure.dao.mapper.access.UserApiKeyMapper;
import cn.pear.ai.gateway.infrastructure.dao.po.access.GatewayPO;
import cn.pear.ai.gateway.infrastructure.dao.po.access.UserApiKeyPO;
import cn.pear.ai.gateway.infrastructure.dao.projection.access.ActiveKeyRow;

import lombok.RequiredArgsConstructor;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * 管理用户凭据及其网关授权范围。
 *
 * @author LTWind
 * @date 2026/11/21
 */
@Repository
@RequiredArgsConstructor
public class ApiKeyRepositoryImpl implements ApiKeyRepository {
    private final UserApiKeyMapper userApiKeyMapper;
    private final UserApiKeyGatewayMapper userApiKeyGatewayMapper;

    @Override
    public Optional<ApiKeyGrant> authorize(byte[] digest, String gateway, LocalDateTime now) {
        return grantInGateway(userApiKeyMapper.activeByDigest(digest, now), gateway);
    }

    @Override
    public Optional<ApiKeyGrant> currentGrant(long userId, long keyId, String gateway, LocalDateTime now) {
        return grantInGateway(userApiKeyMapper.activeById(userId, keyId, now), gateway);
    }

    private Optional<ApiKeyGrant> grantInGateway(ActiveKeyRow key, String gateway) {
        if (key == null) {
            return Optional.empty();
        }
        GatewayPO target = userApiKeyMapper.grantedGateway(key.userId(), key.keyId(), gateway);
        return Optional.of(new ApiKeyGrant(key.userId(), key.keyId(), target == null ? null : target.getGatewayName(),
                target == null ? null : target.getGatewayDesc(), target == null ? null : target.getServerVersion(),
                key.rateLimitPerHour()));
    }

    @Override
    public long createKey(
            long userId,
            String name,
            byte[] digest,
            String prefix,
            LocalDateTime expiry,
            List<String> gateways,
            Long rateLimitPerHour) {
        UserApiKeyPO row =
                UserApiKeyPO.builder()
                        .userId(userId)
                        .keyName(name)
                        .keyHash(digest)
                        .keyPrefix(prefix)
                        .expireTime(expiry)
                        .rateLimitPerHour(rateLimitPerHour)
                        .build();
        try {
            userApiKeyMapper.insertKey(row);
        } catch (DuplicateKeyException duplicate) {
            throw new BizException(BizErrorCodeEnum.IDENTIFIER_CONFLICT, duplicate);
        }
        insertGrants(row.getId(), gateways);
        return row.getId();
    }

    @Override
    public boolean setRateLimit(long userId, long keyId, Long rateLimitPerHour) {
        if (userApiKeyMapper.ownedKeyId(userId, keyId) == null) {
            return false;
        }
        userApiKeyMapper.setRateLimit(userId, keyId, rateLimitPerHour);
        return true;
    }

    @Override
    public boolean replaceScope(long userId, long keyId, List<String> gateways) {
        if (userApiKeyMapper.ownedKeyId(userId, keyId) == null) {
            return false;
        }
        userApiKeyGatewayMapper.clearScope(keyId);
        insertGrants(keyId, gateways);
        return true;
    }

    private void insertGrants(long keyId, List<String> gateways) {
        if (!gateways.isEmpty()) {
            userApiKeyGatewayMapper.addScope(keyId, gateways);
        }
    }

    @Override
    public boolean deleteKey(long userId, long keyId) {
        if (userApiKeyMapper.ownedKeyId(userId, keyId) == null) {
            return false;
        }
        userApiKeyGatewayMapper.clearScope(keyId);
        return userApiKeyMapper.deleteKey(userId, keyId) == 1;
    }

    @Override
    public List<ApiKeySummary> keys(long userId) {
        return userApiKeyMapper.keys(userId).stream()
                .map(
                        row ->
                                new ApiKeySummary(
                                        row.getId(),
                                        row.getKeyName(),
                                        row.getKeyPrefix(),
                                        row.getExpireTime(),
                                        row.getStatus(),
                                        row.getRateLimitPerHour()))
                .toList();
    }

    @Override
    public Optional<List<String>> scope(long userId, long keyId) {
        return userApiKeyMapper.ownKey(userId, keyId)
                ? Optional.of(userApiKeyGatewayMapper.scope(keyId))
                : Optional.empty();
    }
}
