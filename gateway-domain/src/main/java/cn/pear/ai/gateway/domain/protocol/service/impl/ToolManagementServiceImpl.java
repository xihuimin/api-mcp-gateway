package cn.pear.ai.gateway.domain.protocol.service.impl;

import static cn.pear.ai.gateway.domain.support.constant.BizErrorCodeEnum.FORBIDDEN;
import static cn.pear.ai.gateway.domain.support.constant.BizErrorCodeEnum.NOT_FOUND;

import cn.pear.ai.gateway.domain.protocol.adapter.port.OpenApiDocumentReader;
import cn.pear.ai.gateway.domain.protocol.adapter.repository.ApiSourceRepository;
import cn.pear.ai.gateway.domain.protocol.adapter.repository.ToolRepository;
import cn.pear.ai.gateway.domain.protocol.model.valobj.OpenApiOriginalOperation;
import cn.pear.ai.gateway.domain.protocol.model.valobj.SourceSummary;
import cn.pear.ai.gateway.domain.protocol.model.valobj.StoredToolDetail;
import cn.pear.ai.gateway.domain.protocol.model.valobj.ToolSummary;
import cn.pear.ai.gateway.domain.protocol.service.ToolManagementService;
import cn.pear.ai.gateway.domain.support.exception.BizException;
import cn.pear.ai.gateway.domain.support.model.valobj.EnableStatusEnum;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

/**
 * 按网关查询工具及来源，并维护其发布状态。
 *
 * @author LTWind
 * @date 2026/12/03
 */
@Service
public class ToolManagementServiceImpl implements ToolManagementService {
    private final OpenApiDocumentReader openApiDocumentReader;
    private final ToolRepository toolRepository;
    private final ApiSourceRepository apiSourceRepository;

    public ToolManagementServiceImpl(
            OpenApiDocumentReader openApiDocumentReader,
            ToolRepository toolRepository,
            ApiSourceRepository apiSourceRepository) {
        this.openApiDocumentReader = openApiDocumentReader;
        this.toolRepository = toolRepository;
        this.apiSourceRepository = apiSourceRepository;
    }

    @Override
    public List<SourceSummary> sources(String gateway) {
        return apiSourceRepository.sources(gateway);
    }

    @Override
    public List<ToolSummary> tools(String gateway) {
        return toolRepository.tools(gateway);
    }

    @Override
    public StoredToolDetail detail(String gateway, long toolId) {
        return toolRepository.detail(gateway, toolId).orElseThrow(() -> new BizException(NOT_FOUND));
    }

    @Override
    public Optional<OpenApiOriginalOperation> originalOperation(StoredToolDetail detail) {
        return openApiDocumentReader.originalOperation(detail.sourceContent(), detail.method(), detail.path());
    }

    @Override
    public void deleteTool(String gateway, long toolId) {
        if (!toolRepository.deleteTool(gateway, toolId)) {
            throw new BizException(NOT_FOUND);
        }
    }

    @Override
    public void setToolStatus(String gateway, long toolId, EnableStatusEnum status) {
        if (!toolRepository.setToolStatus(gateway, toolId, status.code())) {
            throw new BizException(FORBIDDEN);
        }
    }

    @Override
    public void setSourceStatus(String gateway, String sourceCode, EnableStatusEnum status) {
        if (!apiSourceRepository.setSourceStatus(gateway, sourceCode, status.code())) {
            throw new BizException(FORBIDDEN);
        }
    }
}
