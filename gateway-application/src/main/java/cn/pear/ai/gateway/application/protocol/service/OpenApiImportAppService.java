package cn.pear.ai.gateway.application.protocol.service;

import cn.pear.ai.gateway.application.protocol.command.ImportOpenApiCommand;
import cn.pear.ai.gateway.application.protocol.command.ImportOpenApiUrlCommand;

public interface OpenApiImportAppService {
    int importOpenApi(ImportOpenApiCommand command);

    int importOpenApiFromUrl(ImportOpenApiUrlCommand command);
}
