package cn.pear.ai.gateway.application.protocol.service.impl;

import cn.pear.ai.gateway.application.protocol.dto.SourceSummaryDTO;
import cn.pear.ai.gateway.application.protocol.dto.ToolDetailDTO;
import cn.pear.ai.gateway.application.protocol.dto.ToolSummaryDTO;
import cn.pear.ai.gateway.application.protocol.service.ToolManagementAppService;
import cn.pear.ai.gateway.domain.access.service.GatewayManagementService;
import cn.pear.ai.gateway.domain.protocol.model.valobj.OpenApiOriginalOperation;
import cn.pear.ai.gateway.domain.protocol.service.ToolManagementService;
import cn.pear.ai.gateway.domain.support.model.valobj.EnableStatusEnum;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class ToolManagementAppServiceImpl implements ToolManagementAppService {
    private final GatewayManagementService gatewayManagementService;
    private final ToolManagementService toolManagementService;

    public ToolManagementAppServiceImpl(
            GatewayManagementService gatewayManagementService,
            ToolManagementService toolManagementService) {
        this.gatewayManagementService = gatewayManagementService;
        this.toolManagementService = toolManagementService;
    }

    /** 列出目标网关的来源及各来源的工具数。 */
    @Transactional(readOnly = true)
    @Override
    public List<SourceSummaryDTO> sources(long userId, String gateway) {
        gatewayManagementService.requireOwner(userId, gateway);
        return toolManagementService.sources(gateway).stream()
                .map(SourceSummaryDTO::from)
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
    @Override
    public List<ToolSummaryDTO> tools(long userId, String gateway) {
        gatewayManagementService.requireOwner(userId, gateway);
        return toolManagementService.tools(gateway).stream()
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
    @Override
    public ToolDetailDTO toolDetail(long userId, String gateway, long toolId) {
        gatewayManagementService.requireOwner(userId, gateway);
        var detail = toolManagementService.detail(gateway, toolId);
        var original = toolManagementService.originalOperation(detail);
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
    @Override
    public void deleteTool(long userId, String gateway, long toolId) {
        gatewayManagementService.requireOwnerForUpdate(userId, gateway);
        toolManagementService.deleteTool(gateway, toolId);
    }

    /** 设置工具的启用状态。 */
    @Transactional
    @Override
    public void setToolStatus(
            long userId,
            String gateway,
            long toolId,
            EnableStatusEnum status) {
        gatewayManagementService.requireOwner(userId, gateway);
        toolManagementService.setToolStatus(gateway, toolId, status);
    }

    /** 设置来源的启用状态。 */
    @Transactional
    @Override
    public void setSourceStatus(
            long userId, String gateway, String sourceCode, EnableStatusEnum status) {
        gatewayManagementService.requireOwner(userId, gateway);
        toolManagementService.setSourceStatus(gateway, sourceCode, status);
    }

}
