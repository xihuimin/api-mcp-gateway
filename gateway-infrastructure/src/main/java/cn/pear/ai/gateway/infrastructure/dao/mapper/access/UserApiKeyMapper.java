package cn.pear.ai.gateway.infrastructure.dao.mapper.access;

import cn.pear.ai.gateway.infrastructure.dao.po.access.UserApiKeyPO;
import cn.pear.ai.gateway.infrastructure.dao.projection.access.ActiveKeyRow;
import cn.pear.ai.gateway.infrastructure.dao.po.access.GatewayPO;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 访问 mcp_user_api_key 及相关业务查询。
 *
 * @author LTWind
 * @date 2026/11/21
 */
public interface UserApiKeyMapper {
    ActiveKeyRow activeByDigest(byte[] digest, LocalDateTime now);

    ActiveKeyRow activeById(long userId, long keyId, LocalDateTime now);

    GatewayPO grantedGateway(long userId, long keyId, String gateway);

    void insertKey(UserApiKeyPO row);

    boolean ownKey(long userId, long keyId);

    Long ownedKeyId(long userId, long keyId);

    void setRateLimit(long userId, long keyId, Long rateLimitPerHour);

    int deleteKey(long userId, long keyId);

    List<UserApiKeyPO> keys(long userId);
}
