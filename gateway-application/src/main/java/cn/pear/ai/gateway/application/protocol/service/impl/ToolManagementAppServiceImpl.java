package cn.pear.ai.gateway.application.protocol.service.impl;

import static cn.pear.ai.gateway.domain.support.constant.BizErrorCodeEnum.FORBIDDEN;
import static cn.pear.ai.gateway.domain.support.constant.BizErrorCodeEnum.NOT_FOUND;

import cn.pear.ai.gateway.application.access.service.AccessAppService;
import cn.pear.ai.gateway.application.protocol.converter.SourceSummaryConverter;
import cn.pear.ai.gateway.application.protocol.dto.SourceSummaryDTO;
import cn.pear.ai.gateway.application.protocol.dto.ToolDetailDTO;
import cn.pear.ai.gateway.application.protocol.dto.ToolSummaryDTO;
import cn.pear.ai.gateway.application.protocol.service.ToolManagementAppService;
import cn.pear.ai.gateway.domain.protocol.adapter.port.OpenApiDocumentReader;
import cn.pear.ai.gateway.domain.protocol.adapter.repository.ApiSourceRepository;
import cn.pear.ai.gateway.domain.protocol.adapter.repository.ToolRepository;
import cn.pear.ai.gateway.domain.protocol.model.valobj.OpenApiOriginalOperation;
import cn.pear.ai.gateway.domain.support.exception.BizException;
import cn.pear.ai.gateway.domain.support.model.valobj.EnableStatusEnum;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class ToolManagementAppServiceImpl implements ToolManagementAppService {
    private final AccessAppService accessAppService;
    private final OpenApiDocumentReader openApiDocumentReader;
    private final ToolRepository toolRepository;
    private final ApiSourceRepository apiSourceRepository;

    public ToolManagementAppServiceImpl(
            AccessAppService accessAppService,
            OpenApiDocumentReader openApiDocumentReader,
            ToolRepository toolRepository,
            ApiSourceRepository apiSourceRepository) {
        this.accessAppService = accessAppService;
        this.openApiDocumentReader = openApiDocumentReader;
        this.toolRepository = toolRepository;
        this.apiSourceRepository = apiSourceRepository;
    }

    /** 列出目标网关的来源及各来源的工具数。 */
    @Transactional(readOnly = true)
    public List<SourceSummaryDTO> sources(long userId, String gateway) {
        accessAppService.requireOwner(userId, gateway);
        return apiSourceRepository.sources(gateway).stream()
                .map(SourceSummaryConverter::toDTO)
                .toList();
    }

    /**
     * 列出指定网关的工具与发布状态。
     *
     * @param userId 当前用户的记录主键
     * @param gateway 目标网关标识
     * @return 工具管理清单
     */
    @Transactional(readOnly = true)
    public List<ToolSummaryDTO> tools(long userId, String gateway) {
        accessAppService.requireOwner(userId, gateway);
        return toolRepository.tools(gateway).stream()
                .map(
                        tool ->
                                new ToolSummaryDTO(
                                        tool.toolId(),
                                        tool.toolName(),
                                        tool.description(),
                                        tool.sourceCode(),
                                        tool.status(),
                                        tool.presentInSource()))
                .toList();
    }

    /** 在管理网关中读取工具详情，不受发布状态限制。 */
    @Transactional(readOnly = true)
    public ToolDetailDTO toolDetail(long userId, String gateway, long toolId) {
        accessAppService.requireOwner(userId, gateway);
        var detail =
                toolRepository
                        .detail(gateway, toolId)
                        .orElseThrow(() -> new BizException(NOT_FOUND));
        var original =
                openApiDocumentReader.originalOperation(
                        detail.sourceContent(), detail.method(), detail.path());
        return new ToolDetailDTO(
                Long.toString(detail.toolId()),
                detail.name(),
                detail.description(),
                detail.sourceCode(),
                detail.sourceName(),
                detail.status(),
                detail.presentInSource(),
                detail.method(),
                detail.path(),
                detail.inputSchema(),
                original.map(OpenApiOriginalOperation::operation).orElse(null),
                original.map(OpenApiOriginalOperation::pathParameters).orElseGet(List::of));
    }

    /** 删除指定工具的发布记录，与同一网关的导入串行执行。 */
    @Transactional
    public void deleteTool(long userId, String gateway, long toolId) {
        accessAppService.requireOwnerForUpdate(userId, gateway);
        if (!toolRepository.deleteTool(gateway, toolId)) {
            throw new BizException(NOT_FOUND);
        }
    }

    /** 设置工具的启用状态。 */
    @Transactional
    public void setToolStatus(
            long userId,
            String gateway,
            long toolId,
            EnableStatusEnum status) {
        accessAppService.requireOwner(userId, gateway);
        if (!toolRepository.setToolStatus(gateway, toolId, status.code())) {
            throw new BizException(FORBIDDEN);
        }
    }

    /** 设置来源的启用状态。 */
    @Transactional
    public void setSourceStatus(
            long userId, String gateway, String sourceCode, EnableStatusEnum status) {
        accessAppService.requireOwner(userId, gateway);
        if (!apiSourceRepository.setSourceStatus(gateway, sourceCode, status.code())) {
            throw new BizException(FORBIDDEN);
        }
    }

}
