package cn.pear.ai.gateway.application.protocol.service;

import cn.pear.ai.gateway.application.protocol.dto.SourceSummaryDTO;
import cn.pear.ai.gateway.application.protocol.dto.ToolDetailDTO;
import cn.pear.ai.gateway.application.protocol.dto.ToolSummaryDTO;
import cn.pear.ai.gateway.domain.support.model.valobj.EnableStatusEnum;

import java.util.List;

public interface ToolManagementAppService {
    List<SourceSummaryDTO> sources(long userId, String gateway);

    List<ToolSummaryDTO> tools(long userId, String gateway);

    ToolDetailDTO toolDetail(long userId, String gateway, long toolId);

    void deleteTool(long userId, String gateway, long toolId);

    void setToolStatus(
            long userId,
            String gateway,
            long toolId,
            EnableStatusEnum status);

    void setSourceStatus(
            long userId, String gateway, String sourceCode, EnableStatusEnum status);
}
