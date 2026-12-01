package cn.pear.ai.gateway.infrastructure.adapter.repository.protocol;

import static cn.pear.ai.gateway.domain.support.constant.BizErrorCodeEnum.INVALID_SPECIFICATION;

import cn.pear.ai.gateway.domain.protocol.adapter.repository.ApiSourceRepository;
import cn.pear.ai.gateway.domain.protocol.model.aggregate.OpenApiPublication;
import cn.pear.ai.gateway.domain.protocol.model.valobj.SourceSummary;
import cn.pear.ai.gateway.domain.protocol.model.valobj.ToolDefinition;
import cn.pear.ai.gateway.domain.protocol.service.ToolPublicationService;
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

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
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
    private final ToolPublicationService planner = new ToolPublicationService();
    private final ApiSourceMapper apiSourceMapper;
    private final HttpTargetMapper httpTargetMapper;
    private final SourceOperationMapper sourceOperationMapper;
    private final OperationTagMapper operationTagMapper;
    private final RequestBindingMapper requestBindingMapper;
    private final GatewayToolMapper gatewayToolMapper;
    private final ToolPOConverter toolPOConverter;

    private final PublicationJson json;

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
    public void publish(
            String gateway,
            String code,
            String name,
            byte[] content,
            String baseUrl,
            OpenApiPublication publication) {
        Map<String, Object> options = new HashMap<>();
        if (baseUrl != null) {
            options.put("baseUrl", baseUrl);
        } else if (publication.fallbackBaseUrl() != null) {
            options.put("fallbackBaseUrl", publication.fallbackBaseUrl());
        }
        byte[] hash = sha256(content);
        ApiSourcePO write =
                ApiSourcePO.builder()
                        .gatewayId(gateway)
                        .sourceCode(code)
                        .sourceName(name)
                        .sourceFormat("OPENAPI")
                        .formatVersion(publication.formatVersion())
                        .sourceContent(content)
                        .contentHash(hash)
                        .sourceOptions(json.json(options))
                        .build();
        ApiSourcePO existingSource = apiSourceMapper.lockSource(gateway, code);
        try {
            long sourceId;
            if (existingSource == null) {
                apiSourceMapper.insertSource(write);
                sourceId = write.getId();
            } else {
                sourceId = existingSource.getId();
                if (Arrays.equals(existingSource.getContentHash(), hash)
                        && json.object(existingSource.getSourceOptions()).equals(options)
                        && existingSource.getSourceName().equals(name)) {
                    publishOperations(gateway, sourceId, publication.tools(), true);
                    return;
                }
                apiSourceMapper.updateSource(write);
            }
            publishOperations(gateway, sourceId, publication.tools(), false);
        } catch (DuplicateKeyException duplicate) {
            throw new BizException(
                    INVALID_SPECIFICATION, "Conflicting publication identifiers", duplicate);
        }
    }

    private void publishOperations(
            String gateway, long sourceId, List<ToolDefinition> definitions, boolean identical) {
        var registered =
                identical
                        ? sourceOperationMapper.unpublishedOperations(sourceId)
                        : sourceOperationMapper.operations(sourceId);
        if (identical && registered.isEmpty()) {
            return;
        }
        var decisions =
                planner.plan(
                        definitions, registered, gatewayToolMapper.toolNames(gateway), identical);
        var targets = identical ? Map.<String, Long>of() : targetsFor(sourceId, definitions);
        if (!identical) {
            sourceOperationMapper.markAbsent(sourceId);
        }
        for (var decision : decisions) {
            var tool = decision.tool();
            var existing = decision.existing();
            long operationId = existing == null ? newId() : existing.operationId();
            var published = toolPOConverter.publishedTool(gateway, operationId, tool);
            if (!identical) {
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
            if (decision.newName() != null) {
                published.setToolId(newId());
                published.setToolName(decision.newName());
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

    private Map<String, Long> targetsFor(long sourceId, List<ToolDefinition> definitions) {
        List<HttpTargetPO> existingTargets = httpTargetMapper.targets(sourceId);
        var existingBaseUrls =
                existingTargets.stream().map(HttpTargetPO::getBaseUrl).collect(Collectors.toSet());
        var missingBaseUrls =
                definitions.stream()
                        .map(tool -> tool.request().baseUrl())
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

    private static byte[] sha256(byte[] bytes) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(bytes);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
