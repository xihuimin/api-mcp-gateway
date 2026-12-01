package cn.pear.ai.gateway.domain.access.service;

import static cn.pear.ai.gateway.domain.support.constant.BizErrorCodeEnum.CONFLICT;
import static cn.pear.ai.gateway.domain.support.constant.BizErrorCodeEnum.FORBIDDEN;

import cn.pear.ai.gateway.domain.access.adapter.repository.GatewayRepository;
import cn.pear.ai.gateway.domain.access.model.valobj.GatewayConfiguration;
import cn.pear.ai.gateway.domain.support.exception.BizException;
import cn.pear.ai.gateway.domain.support.model.valobj.EnableStatusEnum;

import java.util.List;
import java.util.UUID;

public class GatewayManagementService {
    private final GatewayRepository gatewayRepository;

    public GatewayManagementService(GatewayRepository gatewayRepository) {
        this.gatewayRepository = gatewayRepository;
    }

    public void requireOwner(long userId, String gateway) {
        if (!gatewayRepository.ownGateway(userId, gateway)) {
            throw new BizException(FORBIDDEN);
        }
    }

    public void requireOwnerForUpdate(long userId, String gateway) {
        if (!gatewayRepository.lockOwnedGateway(userId, gateway)) {
            throw new BizException(FORBIDDEN);
        }
    }

    public List<String> ownedScope(long userId, List<String> gateways) {
        List<String> selected = gateways.stream().distinct().sorted().toList();
        if (!selected.isEmpty()
                && gatewayRepository.ownedCount(userId, selected) != selected.size()) {
            throw new BizException(FORBIDDEN);
        }
        return selected;
    }

    public List<GatewayConfiguration> gateways(long userId) {
        return gatewayRepository.gateways(userId);
    }

    public String createGateway(
            long userId,
            String name,
            String description,
            String serverVersion,
            EnableStatusEnum status) {
        String gatewayId = UUID.randomUUID().toString();
        gatewayRepository.createGateway(
                userId,
                new GatewayConfiguration(
                        gatewayId, name, description, serverVersion, status.code(), 1));
        return gatewayId;
    }

    public void updateGateway(long userId, GatewayConfiguration gateway) {
        requireOwner(userId, gateway.gatewayId());
        if (!gatewayRepository.updateGateway(userId, gateway)) {
            throw new BizException(CONFLICT);
        }
    }
}
