package cn.pear.ai.gateway.infrastructure.adapter.repository.access;

import cn.pear.ai.gateway.domain.access.adapter.repository.GatewayRepository;
import cn.pear.ai.gateway.domain.access.model.valobj.GatewayConfiguration;
import cn.pear.ai.gateway.domain.support.constant.BizErrorCodeEnum;
import cn.pear.ai.gateway.domain.support.exception.BizException;
import cn.pear.ai.gateway.infrastructure.dao.mapper.access.GatewayMapper;
import cn.pear.ai.gateway.infrastructure.dao.po.access.GatewayPO;

import lombok.RequiredArgsConstructor;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 管理网关配置与归属。
 *
 * @author LTWind
 * @date 2026/11/21
 */
@Repository
@RequiredArgsConstructor
public class GatewayRepositoryImpl implements GatewayRepository {
    private final GatewayMapper gatewayMapper;

    @Override
    public List<GatewayConfiguration> gateways(long userId) {
        return gatewayMapper.gateways(userId).stream()
                .map(
                        row ->
                                new GatewayConfiguration(
                                        row.getGatewayId(),
                                        row.getGatewayName(),
                                        row.getGatewayDesc(),
                                        row.getServerVersion(),
                                        row.getStatus(),
                                        row.getVersion()))
                .toList();
    }

    @Override
    public boolean ownGateway(long userId, String gateway) {
        return gatewayMapper.ownGateway(userId, gateway);
    }

    @Override
    public boolean lockOwnedGateway(long userId, String gateway) {
        return gatewayMapper.ownedGatewayId(userId, gateway) != null;
    }

    @Override
    public int ownedCount(long userId, List<String> gateways) {
        return gatewayMapper.ownedCount(userId, gateways);
    }

    @Override
    public void createGateway(long userId, GatewayConfiguration gateway) {
        try {
            gatewayMapper.createGateway(gatewayRow(userId, gateway));
        } catch (DuplicateKeyException duplicate) {
            throw new BizException(BizErrorCodeEnum.IDENTIFIER_CONFLICT, duplicate);
        }
    }

    @Override
    public boolean updateGateway(long userId, GatewayConfiguration gateway) {
        return gatewayMapper.updateGateway(gatewayRow(userId, gateway));
    }

    private GatewayPO gatewayRow(long userId, GatewayConfiguration gateway) {
        return GatewayPO.builder()
                .userId(userId)
                .gatewayId(gateway.gatewayId())
                .gatewayName(gateway.gatewayName())
                .gatewayDesc(gateway.gatewayDesc())
                .serverVersion(gateway.serverVersion())
                .status(gateway.status())
                .version(gateway.version())
                .build();
    }
}
