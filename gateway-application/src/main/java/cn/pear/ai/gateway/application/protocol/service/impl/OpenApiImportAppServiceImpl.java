package cn.pear.ai.gateway.application.protocol.service.impl;

import cn.pear.ai.gateway.application.access.service.AccessAppService;
import cn.pear.ai.gateway.application.protocol.command.ImportOpenApiCommand;
import cn.pear.ai.gateway.application.protocol.command.ImportOpenApiUrlCommand;
import cn.pear.ai.gateway.application.protocol.service.OpenApiImportAppService;
import cn.pear.ai.gateway.application.protocol.service.ToolRegistrationAppService;
import cn.pear.ai.gateway.application.support.logging.LogIdentifiers;
import cn.pear.ai.gateway.domain.protocol.adapter.port.OpenApiDocumentReader;
import cn.pear.ai.gateway.domain.support.adapter.port.OpenApiSourceGateway;

import lombok.extern.slf4j.Slf4j;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.concurrent.TimeUnit;

@Service
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Slf4j
public class OpenApiImportAppServiceImpl implements OpenApiImportAppService {
    private final AccessAppService accessAppService;
    private final OpenApiDocumentReader openApiDocumentReader;
    private final ToolRegistrationAppService toolRegistrationAppService;
    private final OpenApiSourceGateway openApiSourceGateway;

    public OpenApiImportAppServiceImpl(
            AccessAppService accessAppService,
            OpenApiDocumentReader openApiDocumentReader,
            ToolRegistrationAppService toolRegistrationAppService,
            OpenApiSourceGateway openApiSourceGateway) {
        this.accessAppService = accessAppService;
        this.openApiDocumentReader = openApiDocumentReader;
        this.toolRegistrationAppService = toolRegistrationAppService;
        this.openApiSourceGateway = openApiSourceGateway;
    }

    /**
     * 解析规范并将其原子发布到当前用户的目标网关。
     *
     * @param command 当前用例的输入命令
     * @return 本次发布的操作数
     */
    public int importOpenApi(ImportOpenApiCommand command) {
        accessAppService.requireOwner(command.userId(), command.gateway());
        return publishOpenApi(command);
    }

    /** 获取远程规范后使用同一发布流程。 */
    public int importOpenApiFromUrl(ImportOpenApiUrlCommand command) {
        accessAppService.requireOwner(command.userId(), command.gateway());
        byte[] specification = openApiSourceGateway.fetch(command.url());
        return publishOpenApi(
                new ImportOpenApiCommand(
                        command.userId(),
                        command.gateway(),
                        command.code(),
                        command.name(),
                        specification,
                        command.baseUrl()));
    }

    private int publishOpenApi(ImportOpenApiCommand command) {
        long started = System.nanoTime();
        String gateway = LogIdentifiers.safe(command.gateway());
        String sourceCode = LogIdentifiers.safe(command.code());
        log.info(
                "OpenAPI import started: gateway={}, sourceCode={}, userId={}",
                gateway,
                sourceCode,
                command.userId());
        var publication =
                openApiDocumentReader.parse(
                        command.specification(), command.baseUrl());
        long parsed = System.nanoTime();
        toolRegistrationAppService.publish(command, publication);
        int toolCount = publication.tools().size();
        log.info(
                "OpenAPI import published: gateway={}, sourceCode={}, toolCount={}, parseMs={}, publishMs={}",
                gateway,
                sourceCode,
                toolCount,
                TimeUnit.NANOSECONDS.toMillis(parsed - started),
                TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - parsed));
        return toolCount;
    }
}
