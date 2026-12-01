package cn.pear.ai.gateway.application.protocol.service.impl;

import cn.pear.ai.gateway.application.access.service.AccessAppService;
import cn.pear.ai.gateway.application.protocol.command.ImportOpenApiCommand;
import cn.pear.ai.gateway.application.protocol.service.ToolRegistrationAppService;
import cn.pear.ai.gateway.domain.protocol.adapter.repository.ApiSourceRepository;
import cn.pear.ai.gateway.domain.protocol.model.aggregate.OpenApiPublication;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ToolRegistrationAppServiceImpl implements ToolRegistrationAppService {
    private final AccessAppService accessAppService;
    private final ApiSourceRepository apiSourceRepository;

    public ToolRegistrationAppServiceImpl(
            AccessAppService accessAppService,
            ApiSourceRepository apiSourceRepository) {
        this.accessAppService = accessAppService;
        this.apiSourceRepository = apiSourceRepository;
    }

    @Transactional
    public void publish(ImportOpenApiCommand command, OpenApiPublication publication) {
        accessAppService.requireOwnerForUpdate(command.userId(), command.gateway());
        apiSourceRepository.publish(
                command.gateway(),
                command.code(),
                command.name(),
                command.specification(),
                command.baseUrl(),
                publication);
    }
}
