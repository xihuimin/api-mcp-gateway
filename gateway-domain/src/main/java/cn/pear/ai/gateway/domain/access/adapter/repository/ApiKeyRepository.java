package cn.pear.ai.gateway.domain.access.adapter.repository;

import cn.pear.ai.gateway.domain.access.model.valobj.ApiKeyGrant;
import cn.pear.ai.gateway.domain.access.model.valobj.ApiKeySummary;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * 管理用户凭据及其网关授权范围。
 *
 * @author LTWind
 * @date 2026/11/21
 */
public interface ApiKeyRepository {
    /**
     * 在当前快照中检查凭据、有效期、用户和目标网关授权。
     *
     * @param digest 用于唯一查找的 SHA-256 摘要
     * @param gateway 目标网关标识
     * @param now 检查有效期的 UTC 时间
     * @return 凭据和授权网关信息，凭据无效时为空
     */
    Optional<ApiKeyGrant> authorize(byte[] digest, String gateway, LocalDateTime now);

    /**
     * 根据本次请求已验证的身份重新读取当前授权。
     *
     * @param userId 凭据所有者
     * @param keyId 已认证的凭据 ID
     * @param gateway 本次请求的目标网关
     * @param now 判定有效期的 UTC 时间
     * @return 当前凭据和授权网关信息，凭据无效时为空
     */
    Optional<ApiKeyGrant> currentGrant(long userId, long keyId, String gateway, LocalDateTime now);

    /**
     * 在同一事务中保存用户凭据及其初始授权。
     *
     * @param userId 当前用户的记录主键
     * @param name 用户设置的凭据名称
     * @param digest 用于唯一查找的 SHA-256 摘要
     * @param prefix 仅用于展示的短前缀
     * @param expiry 可空的 UTC 过期时间
     * @param gateways 已校验归属的网关列表
     * @param rateLimitPerHour 小时上限，空值使用默认额度
     * @return 凭据记录主键
     */
    long createKey(
            long userId,
            String name,
            byte[] digest,
            String prefix,
            LocalDateTime expiry,
            List<String> gateways,
            Long rateLimitPerHour);

    /** 设置用户持有的凭据的小时额度。空值恢复到部署默认额度。 */
    boolean setRateLimit(long userId, long keyId, Long rateLimitPerHour);

    /**
     * 替换用户持有的凭据的全部授权。并发修改同一凭据时串行写入。
     *
     * @param userId 当前用户的记录主键
     * @param keyId 凭据记录主键
     * @param gateways 已校验归属的网关列表，空列表表示清空授权
     * @return 当前用户是否持有该凭据
     */
    boolean replaceScope(long userId, long keyId, List<String> gateways);

    /**
     * 永久删除用户持有的凭据及其全部网关授权。
     *
     * @param userId 当前用户的记录主键
     * @param keyId 凭据记录主键
     * @return 是否删除了当前用户持有的凭据
     */
    boolean deleteKey(long userId, long keyId);

    /**
     * 列出用户的凭据展示信息。
     *
     * @param userId 当前用户的记录主键
     * @return 用户可查看的凭据摘要
     */
    List<ApiKeySummary> keys(long userId);

    /**
     * 查询凭据的网关授权范围。
     *
     * @param userId 当前用户的记录主键
     * @param keyId 凭据记录主键
     * @return 当前授权列表。用户未持有该凭据时返回 Optional.empty()
     */
    Optional<List<String>> scope(long userId, long keyId);
}
