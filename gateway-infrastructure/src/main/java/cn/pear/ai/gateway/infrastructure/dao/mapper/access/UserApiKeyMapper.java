package cn.pear.ai.gateway.infrastructure.dao.mapper.access;

import cn.pear.ai.gateway.infrastructure.dao.po.access.UserApiKeyPO;
import cn.pear.ai.gateway.infrastructure.dao.projection.access.GrantRow;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 访问 mcp_user_api_key 及相关业务查询。
 *
 * @author LTWind
 * @date 2026/11/21
 */
public interface UserApiKeyMapper {
    GrantRow authorize(byte[] digest, String gateway, LocalDateTime now);

    void insertKey(UserApiKeyPO row);

    boolean ownKey(long userId, long keyId);

    Long ownedKeyId(long userId, long keyId);

    void setRateLimit(long userId, long keyId, Long rateLimitPerHour);

    void revoke(long userId, long keyId);

    List<UserApiKeyPO> keys(long userId);
}
