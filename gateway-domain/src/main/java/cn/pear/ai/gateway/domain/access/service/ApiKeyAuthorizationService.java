package cn.pear.ai.gateway.domain.access.service;

import cn.pear.ai.gateway.domain.access.model.valobj.ApiKeyGrant;
import cn.pear.ai.gateway.domain.access.model.valobj.ApiKeySummary;
import cn.pear.ai.gateway.domain.access.model.valobj.IssuedApiKey;
import cn.pear.ai.gateway.domain.support.exception.BizException;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 生成客户端 Key，按当前状态、有效期和网关授权校验每个请求。
 *
 * @author LTWind
 * @date 2026/12/01
 */
public interface ApiKeyAuthorizationService {
    /**
     * 校验调用方持有的凭据及其对目标网关的授权。
     *
     * @param bearer 客户端提供的 Bearer 头
     * @param gateway 目标网关标识
     * @return 本次请求生效的授权信息
     * @throws BizException 凭据失效或网关未授权时抛出
     */
    ApiKeyGrant authorize(String bearer, String gateway);

    /**
     * 在端点读快照内校验已认证的调用方仍有权访问目标网关。
     *
     * @param userId 凭据所有者
     * @param keyId 已认证的凭据 ID
     * @param gateway 目标网关
     * @throws BizException 用户、凭据或网关授权已失效
     */
    void requireCurrentGrant(long userId, long keyId, String gateway);

    /**
     * 为用户签发仅保存摘要的客户端 Key。
     *
     * @param userId 所有者主键
     * @param name 管理端展示名称
     * @param ownedGateways 已核对归属的网关集合
     * @param expiry 到期时刻，可为空
     * @param rateLimitPerHour 每小时额度覆盖值，可为空
     * @return 新 Key 的标识与一次性原值
     */
    IssuedApiKey issue(long userId, String name, List<String> ownedGateways, LocalDateTime expiry,
            Long rateLimitPerHour);

    /**
     * 设置当前用户持有的 Key 的小时额度。
     *
     * @param userId Key 所有者
     * @param keyId 凭据记录主键
     * @param rateLimitPerHour 可空的每小时额度覆盖值
     * @throws BizException Key 不属于用户时抛出
     */
    void setKeyRateLimit(long userId, long keyId, Long rateLimitPerHour);

    /**
     * 以已核对归属的网关替换此 Key 的授权范围。
     *
     * @param userId 当前用户记录主键
     * @param keyId 用户凭据记录主键
     * @param gateways 已核对归属的网关标识列表，空列表表示清空授权
     */
    void replaceScope(long userId, long keyId, List<String> gateways);

    /**
     * 读取指定凭据当前的网关授权。
     *
     * @param userId 当前用户记录主键
     * @param keyId 用户凭据记录主键
     * @return 已授权的网关标识列表
     */
    List<String> scope(long userId, long keyId);

    /**
     * 永久删除当前用户的凭据及其网关授权。
     *
     * @param userId 当前用户记录主键
     * @param keyId 用户凭据记录主键
     */
    void deleteKey(long userId, long keyId);

    /**
     * 列出用户的凭据摘要。
     *
     * @param userId 凭据所有者
     * @return 可展示的凭据元数据
     */
    List<ApiKeySummary> keys(long userId);
}
