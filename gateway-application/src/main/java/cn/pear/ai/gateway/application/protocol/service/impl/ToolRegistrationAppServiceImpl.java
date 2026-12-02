package cn.pear.ai.gateway.application.protocol.service.impl;

import cn.pear.ai.gateway.application.protocol.service.ToolRegistrationAppService;
import cn.pear.ai.gateway.application.protocol.command.ImportOpenApiCommand;
import cn.pear.ai.gateway.domain.access.service.GatewayManagementService;
import cn.pear.ai.gateway.domain.protocol.model.aggregate.OpenApiPublication;
import cn.pear.ai.gateway.domain.protocol.service.ToolPublicationService;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ToolRegistrationAppServiceImpl implements ToolRegistrationAppService {
    private final GatewayManagementService gatewayManagementService;
    private final ToolPublicationService toolPublicationService;

    public ToolRegistrationAppServiceImpl(
            GatewayManagementService gatewayManagementService,
            ToolPublicationService toolPublicationService) {
        this.gatewayManagementService = gatewayManagementService;
        this.toolPublicationService = toolPublicationService;
    }

    @Transactional
    @Override
    public void publish(ImportOpenApiCommand command, OpenApiPublication publication) {
        gatewayManagementService.requireOwnerForUpdate(command.userId(), command.gateway());
        toolPublicationService.publish(
                command.gateway(),
                command.code(),
                command.name(),
                command.specification(),
                command.baseUrl(),
                publication);
    }
}
