package cn.pear.ai.gateway.infrastructure.adapter.repository.protocol;

import cn.pear.ai.gateway.domain.protocol.adapter.repository.ToolRepository;
import cn.pear.ai.gateway.domain.protocol.model.valobj.StoredToolDetail;
import cn.pear.ai.gateway.domain.protocol.model.valobj.ToolSummary;
import cn.pear.ai.gateway.infrastructure.dao.PublicationJson;
import cn.pear.ai.gateway.infrastructure.dao.mapper.protocol.GatewayToolMapper;
import cn.pear.ai.gateway.infrastructure.dao.projection.protocol.ToolSummaryRow;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * 管理已发布工具及调用配置。
 *
 * @author LTWind
 * @date 2026/11/21
 */
@Repository
@RequiredArgsConstructor
public class ToolRepositoryImpl implements ToolRepository {
    private final GatewayToolMapper gatewayToolMapper;
    private final PublicationJson publicationJson;

    @Override
    public List<ToolSummary> tools(String gateway) {
        return gatewayToolMapper.tools(gateway).stream().map(this::summary).toList();
    }

    private ToolSummary summary(ToolSummaryRow row) {
        return new ToolSummary(
                row.toolId(),
                row.toolName(),
                row.toolDescription(),
                row.sourceCode(),
                row.status(),
                row.presentInSource());
    }

    @Override
    public Optional<StoredToolDetail> detail(String gateway, long toolId) {
        return Optional.ofNullable(gatewayToolMapper.detail(gateway, toolId))
                .map(
                        row ->
                                new StoredToolDetail(
                                        row.toolId(),
                                        row.toolName(),
                                        row.toolDescription(),
                                        publicationJson.object(row.inputSchema()),
                                        row.sourceCode(),
                                        row.sourceName(),
                                        row.status(),
                                        row.presentInSource(),
                                        row.method(),
                                        row.path(),
                                        row.sourceContent()));
    }

    @Override
    public boolean setToolStatus(String gateway, long toolId, int status) {
        return gatewayToolMapper.setToolStatus(gateway, toolId, status);
    }

    @Override
    public boolean deleteTool(String gateway, long toolId) {
        return gatewayToolMapper.deleteTool(gateway, toolId);
    }
}
