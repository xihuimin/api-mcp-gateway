package cn.pear.ai.gateway.infrastructure.adapter.repository.protocol;

import static cn.pear.ai.gateway.domain.support.constant.BizErrorCodeEnum.INVALID_SPECIFICATION;

import cn.pear.ai.gateway.domain.protocol.adapter.repository.ApiSourceRepository;
import cn.pear.ai.gateway.domain.protocol.model.valobj.OperationPublication;
import cn.pear.ai.gateway.domain.protocol.model.valobj.RegisteredOperation;
import cn.pear.ai.gateway.domain.protocol.model.valobj.SourcePublication;
import cn.pear.ai.gateway.domain.protocol.model.valobj.SourceSummary;
import cn.pear.ai.gateway.domain.protocol.model.valobj.StoredSourcePublication;
import cn.pear.ai.gateway.domain.support.exception.BizException;
import cn.pear.ai.gateway.infrastructure.dao.PublicationJson;
import cn.pear.ai.gateway.infrastructure.dao.mapper.protocol.ApiSourceMapper;
import cn.pear.ai.gateway.infrastructure.dao.mapper.protocol.GatewayToolMapper;
import cn.pear.ai.gateway.infrastructure.dao.mapper.protocol.HttpTargetMapper;
import cn.pear.ai.gateway.infrastructure.dao.mapper.protocol.OperationTagMapper;
import cn.pear.ai.gateway.infrastructure.dao.mapper.protocol.RequestBindingMapper;
import cn.pear.ai.gateway.infrastructure.dao.mapper.protocol.SourceOperationMapper;
import cn.pear.ai.gateway.infrastructure.dao.po.protocol.ApiSourcePO;
import cn.pear.ai.gateway.infrastructure.dao.po.protocol.HttpTargetPO;

import lombok.RequiredArgsConstructor;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.Collectors;

/**
 * 管理来源原文、发布和重导。
 *
 * @author LTWind
 * @date 2026/11/21
 */
@Repository
@RequiredArgsConstructor
public class ApiSourceRepositoryImpl implements ApiSourceRepository {
    private final ApiSourceMapper apiSourceMapper;
    private final HttpTargetMapper httpTargetMapper;
    private final SourceOperationMapper sourceOperationMapper;
    private final OperationTagMapper operationTagMapper;
    private final RequestBindingMapper requestBindingMapper;
    private final GatewayToolMapper gatewayToolMapper;
    private final ToolPOConverter toolPOConverter;

    private final PublicationJson publicationJson;

    @Override
    public List<SourceSummary> sources(String gateway) {
        return apiSourceMapper.sources(gateway).stream()
                .map(
                        row ->
                                new SourceSummary(
                                        row.code(),
                                        row.name(),
                                        row.status(),
                                        row.version(),
                                        row.toolCount()))
                .toList();
    }

    @Override
    public boolean setSourceStatus(String gateway, String code, int status) {
        return apiSourceMapper.setSourceStatus(gateway, code, status);
    }

    @Override
    public Optional<StoredSourcePublication> lockSource(String gateway, String code) {
        return Optional.ofNullable(apiSourceMapper.lockSource(gateway, code))
                .map(row -> new StoredSourcePublication(
                        row.getId(), row.getSourceName(), row.getContentHash(),
                        publicationJson.object(row.getSourceOptions())));
    }

    @Override
    public long insertSource(SourcePublication source) {
        var row = sourceRow(source);
        write(() -> apiSourceMapper.insertSource(row));
        return row.getId();
    }

    @Override
    public void updateSource(SourcePublication source) {
        write(() -> apiSourceMapper.updateSource(sourceRow(source)));
    }

    private ApiSourcePO sourceRow(SourcePublication source) {
        return ApiSourcePO.builder()
                .gatewayId(source.gateway())
                .sourceCode(source.code())
                .sourceName(source.name())
                .sourceFormat("OPENAPI")
                .formatVersion(source.formatVersion())
                .sourceContent(source.content())
                .contentHash(source.contentHash())
                .sourceOptions(publicationJson.json(source.options()))
                .build();
    }

    @Override
    public List<RegisteredOperation> registeredOperations(long sourceId, boolean restoreOnly) {
        return restoreOnly
                ? sourceOperationMapper.unpublishedOperations(sourceId)
                : sourceOperationMapper.operations(sourceId);
    }

    @Override
    public List<String> toolNames(String gateway) {
        return gatewayToolMapper.toolNames(gateway);
    }

    @Override
    public void saveOperations(
            String gateway, long sourceId, List<OperationPublication> changes, boolean restoreOnly) {
        write(() -> writeOperations(gateway, sourceId, changes, restoreOnly));
    }

    private void writeOperations(
            String gateway, long sourceId, List<OperationPublication> changes, boolean restoreOnly) {
        var targets = restoreOnly ? Map.<String, Long>of() : targetsFor(sourceId, changes);
        if (!restoreOnly) {
            sourceOperationMapper.markAbsent(sourceId);
        }
        for (var decision : changes) {
            var tool = decision.tool();
            var existing = decision.existing();
            long operationId = existing == null ? newId() : existing.operationId();
            var published = toolPOConverter.publishedTool(gateway, operationId, tool);
            if (!restoreOnly) {
                var operation =
                        toolPOConverter.operation(
                                sourceId, targets.get(tool.request().baseUrl()), operationId, tool);
                if (existing == null) {
                    requireSameSource(sourceOperationMapper.insertOperation(operation));
                } else {
                    requireSameSource(sourceOperationMapper.updateOperation(operation));
                    operationTagMapper.deleteTags(operationId);
                    requestBindingMapper.deleteBindings(operationId);
                }
                if (!tool.tags().isEmpty()) {
                    operationTagMapper.insertTags(toolPOConverter.tags(operationId, tool.tags()));
                }
                if (!tool.request().bindings().isEmpty()) {
                    requestBindingMapper.insertBindings(
                            toolPOConverter.bindings(operationId, tool.request().bindings()));
                }
            }
            if (decision.newToolName() != null) {
                published.setToolId(newId());
                published.setToolName(decision.newToolName());
                gatewayToolMapper.insertTool(published);
            } else {
                gatewayToolMapper.updateTool(published);
            }
        }
    }

    private void requireSameSource(int affected) {
        if (affected != 1) {
            throw new BizException(
                    INVALID_SPECIFICATION, "Operation target does not belong to this source");
        }
    }

    private Map<String, Long> targetsFor(long sourceId, List<OperationPublication> changes) {
        List<HttpTargetPO> existingTargets = httpTargetMapper.targets(sourceId);
        var existingBaseUrls =
                existingTargets.stream().map(HttpTargetPO::getBaseUrl).collect(Collectors.toSet());
        var missingBaseUrls =
                changes.stream()
                        .map(decision -> decision.tool().request().baseUrl())
                        .distinct()
                        .filter(url -> !existingBaseUrls.contains(url))
                        .toList();
        if (!missingBaseUrls.isEmpty()) {
            httpTargetMapper.insertTargets(
                    missingBaseUrls.stream()
                            .map(
                                    url ->
                                            HttpTargetPO.builder()
                                                    .sourceId(sourceId)
                                                    .baseUrl(url)
                                                    .build())
                            .toList());
            existingTargets = httpTargetMapper.targets(sourceId);
        }
        return existingTargets.stream()
                .collect(Collectors.toMap(HttpTargetPO::getBaseUrl, HttpTargetPO::getId));
    }

    private static long newId() {
        return ThreadLocalRandom.current().nextLong(1, Long.MAX_VALUE);
    }

    private static void write(Runnable mutation) {
        try {
            mutation.run();
        } catch (DuplicateKeyException duplicate) {
            throw new BizException(
                    INVALID_SPECIFICATION, "Conflicting publication identifiers", duplicate);
        }
    }
}
