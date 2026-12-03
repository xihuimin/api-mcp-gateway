package cn.pear.ai.gateway.domain.access.service;

import cn.pear.ai.gateway.domain.access.model.valobj.GatewayConfiguration;
import cn.pear.ai.gateway.domain.support.exception.BizException;
import cn.pear.ai.gateway.domain.support.model.valobj.EnableStatusEnum;

import java.util.List;

/**
 * 管理网关配置、归属和授权范围。
 *
 * @author LTWind
 * @date 2026/12/03
 */
public interface GatewayManagementService {
    /**
     * 校验网关归属。
     *
     * @param userId 当前用户主键
     * @param gateway 网关标识
     * @throws BizException 网关不属于当前用户
     */
    void requireOwner(long userId, String gateway);

    /**
     * 校验网关归属并锁定该网关，锁保持至当前事务结束。
     *
     * @param userId 当前用户主键
     * @param gateway 网关标识
     * @throws BizException 网关不属于当前用户
     */
    void requireOwnerForUpdate(long userId, String gateway);

    /**
     * 校验待授权的网关均由当前用户拥有。
     *
     * @param userId 当前用户主键
     * @param gateways 待校验的网关标识
     * @return 去重并排序的网关标识
     * @throws BizException 存在不属于当前用户的网关
     */
    List<String> ownedScope(long userId, List<String> gateways);

    /**
     * 查询当前用户拥有的网关配置。
     *
     * @param userId 当前用户主键
     * @return 用户拥有的网关列表
     */
    List<GatewayConfiguration> gateways(long userId);

    /**
     * 为当前用户创建网关。
     *
     * @param userId 所有者主键
     * @param name 网关名称
     * @param description 网关说明
     * @param serverVersion MCP 服务版本
     * @param status 初始启用状态
     * @return 新建网关的标识
     */
    String create(
            long userId,
            String name,
            String description,
            String serverVersion,
            EnableStatusEnum status);

    /**
     * 根据调用方持有的配置版本更新网关。
     *
     * @param userId 当前用户主键
     * @param gateway 包含预期版本的网关配置
     * @throws BizException 网关不属于当前用户或配置版本冲突
     */
    void update(long userId, GatewayConfiguration gateway);
}
