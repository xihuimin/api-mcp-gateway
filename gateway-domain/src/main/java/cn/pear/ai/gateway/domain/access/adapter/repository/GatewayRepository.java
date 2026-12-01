package cn.pear.ai.gateway.domain.access.adapter.repository;

import cn.pear.ai.gateway.domain.access.model.valobj.GatewayConfiguration;

import java.util.List;

/**
 * 管理网关配置与归属。
 *
 * @author LTWind
 * @date 2026/11/21
 */
public interface GatewayRepository {
    /**
     * 查询用户拥有的网关。
     *
     * @param userId 当前用户的记录主键
     * @return 用户拥有的网关及其配置
     */
    List<GatewayConfiguration> gateways(long userId);

    /**
     * 检查网关归属。
     *
     * @param userId 当前用户的记录主键
     * @param gateway 目标网关标识
     * @return 网关属于该用户时返回 true
     */
    boolean ownGateway(long userId, String gateway);

    /** 检查归属并锁定网关，锁保持至当前事务结束。 */
    boolean lockOwnedGateway(long userId, String gateway);

    /**
     * 统计归属匹配的网关数。
     *
     * @param userId 当前用户的记录主键
     * @param gateways 待校验或授予的网关集合
     * @return 归属匹配的网关数
     */
    int ownedCount(long userId, List<String> gateways);

    /**
     * 保存新建网关。
     *
     * @param userId 当前用户的记录主键
     * @param gateway 待保存的网关配置
     */
    void createGateway(long userId, GatewayConfiguration gateway);

    /**
     * 按归属和版本更新网关。
     *
     * @param userId 当前用户的记录主键
     * @param gateway 待更新的配置及调用方持有的版本
     * @return 归属和版本均匹配且更新成功时返回 true
     */
    boolean updateGateway(long userId, GatewayConfiguration gateway);
}
