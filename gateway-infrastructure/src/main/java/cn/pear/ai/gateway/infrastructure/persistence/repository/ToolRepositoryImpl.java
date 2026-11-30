package cn.pear.ai.gateway.infrastructure.persistence.repository;

import cn.pear.ai.gateway.domain.model.tool.StoredToolDetail;
import cn.pear.ai.gateway.domain.model.tool.ToolDescription;
import cn.pear.ai.gateway.domain.model.tool.ToolExecution;
import cn.pear.ai.gateway.domain.model.tool.ToolSummary;
import cn.pear.ai.gateway.domain.repository.ToolRepository;
import cn.pear.ai.gateway.infrastructure.converter.ToolPOConverter;
import cn.pear.ai.gateway.infrastructure.persistence.mapper.GatewayToolMapper;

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
    private final ToolPOConverter toolPOConverter;

    @Override
    public List<ToolSummary> tools(String gateway) {
        return gatewayToolMapper.tools(gateway).stream()
                .map(
                        row ->
                                new ToolSummary(
                                        row.toolId(),
                                        row.toolName(),
                                        row.toolDescription(),
                                        row.sourceCode(),
                                        row.status(),
                                        row.presentInSource()))
                .toList();
    }

    @Override
    public Optional<StoredToolDetail> detail(String gateway, long toolId) {
        return Optional.ofNullable(gatewayToolMapper.detail(gateway, toolId))
                .map(
                        row -> new StoredToolDetail(
                                row.toolId(),
                                new ToolDescription(
                                        row.toolName(),
                                        row.toolDescription(),
                                        toolPOConverter.object(row.inputSchema())),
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

    @Override
    public List<ToolDescription> list(String gateway) {
        return gatewayToolMapper.list(gateway).stream()
                .map(
                        row ->
                                new ToolDescription(
                                        row.getToolName(),
                                        row.getToolDescription(),
                                        toolPOConverter.object(row.getInputSchema())))
                .toList();
    }

    @Override
    public Optional<ToolExecution> find(String gateway, String name) {
        return toolPOConverter.execution(gatewayToolMapper.find(gateway, name));
    }
}
