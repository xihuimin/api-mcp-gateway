package cn.pear.ai.gateway.application.protocol.service;

import cn.pear.ai.gateway.application.protocol.command.ImportOpenApiCommand;
import cn.pear.ai.gateway.domain.protocol.model.aggregate.OpenApiPublication;

public interface ToolRegistrationAppService {
    void publish(ImportOpenApiCommand command, OpenApiPublication publication);
}
