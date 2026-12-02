package cn.pear.ai.gateway.domain.protocol.service;

import static cn.pear.ai.gateway.domain.support.constant.BizErrorCodeEnum.FORBIDDEN;
import static cn.pear.ai.gateway.domain.support.constant.BizErrorCodeEnum.NOT_FOUND;

import cn.pear.ai.gateway.domain.protocol.adapter.port.OpenApiDocumentReader;
import cn.pear.ai.gateway.domain.protocol.adapter.repository.ApiSourceRepository;
import cn.pear.ai.gateway.domain.protocol.adapter.repository.ToolRepository;
import cn.pear.ai.gateway.domain.protocol.model.valobj.OpenApiOriginalOperation;
import cn.pear.ai.gateway.domain.protocol.model.valobj.SourceSummary;
import cn.pear.ai.gateway.domain.protocol.model.valobj.StoredToolDetail;
import cn.pear.ai.gateway.domain.protocol.model.valobj.ToolSummary;
import cn.pear.ai.gateway.domain.support.exception.BizException;
import cn.pear.ai.gateway.domain.support.model.valobj.EnableStatusEnum;

import java.util.List;
import java.util.Optional;

public class ToolManagementService {
    private final OpenApiDocumentReader openApiDocumentReader;
    private final ToolRepository toolRepository;
    private final ApiSourceRepository apiSourceRepository;

    public ToolManagementService(
            OpenApiDocumentReader openApiDocumentReader,
            ToolRepository toolRepository,
            ApiSourceRepository apiSourceRepository) {
        this.openApiDocumentReader = openApiDocumentReader;
        this.toolRepository = toolRepository;
        this.apiSourceRepository = apiSourceRepository;
    }

    public List<SourceSummary> sources(String gateway) {
        return apiSourceRepository.sources(gateway);
    }

    public List<ToolSummary> tools(String gateway) {
        return toolRepository.tools(gateway);
    }

    public StoredToolDetail detail(String gateway, long toolId) {
        return toolRepository.detail(gateway, toolId).orElseThrow(() -> new BizException(NOT_FOUND));
    }

    public Optional<OpenApiOriginalOperation> originalOperation(StoredToolDetail detail) {
        return openApiDocumentReader.originalOperation(detail.sourceContent(), detail.method(), detail.path());
    }

    public void deleteTool(String gateway, long toolId) {
        if (!toolRepository.deleteTool(gateway, toolId)) {
            throw new BizException(NOT_FOUND);
        }
    }

    public void setToolStatus(String gateway, long toolId, EnableStatusEnum status) {
        if (!toolRepository.setToolStatus(gateway, toolId, status.code())) {
            throw new BizException(FORBIDDEN);
        }
    }

    public void setSourceStatus(String gateway, String sourceCode, EnableStatusEnum status) {
        if (!apiSourceRepository.setSourceStatus(gateway, sourceCode, status.code())) {
            throw new BizException(FORBIDDEN);
        }
    }
}
