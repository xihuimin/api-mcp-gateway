package cn.pear.ai.gateway.infrastructure.dao.mapper.access;

import cn.pear.ai.gateway.infrastructure.dao.po.access.GatewayPO;

import java.util.List;

/**
 * 访问 mcp_gateway 及相关业务查询。
 *
 * @author LTWind
 * @date 2026/11/21
 */
public interface GatewayMapper {
    int ownedCount(long userId, List<String> gateways);

    boolean ownGateway(long userId, String gateway);

    Long ownedGatewayId(long userId, String gateway);

    void createGateway(GatewayPO row);

    boolean updateGateway(GatewayPO row);

    List<GatewayPO> gateways(long userId);
}
