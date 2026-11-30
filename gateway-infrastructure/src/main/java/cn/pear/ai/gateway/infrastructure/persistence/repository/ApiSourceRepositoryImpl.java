package cn.pear.ai.gateway.infrastructure.persistence.repository;

import static cn.pear.ai.gateway.domain.constant.BizErrorCodeEnum.INVALID_SPECIFICATION;

import cn.pear.ai.gateway.domain.exception.BizException;
import cn.pear.ai.gateway.domain.model.source.OpenApiPublication;
import cn.pear.ai.gateway.domain.model.source.SourceSummary;
import cn.pear.ai.gateway.domain.model.tool.Tool;
import cn.pear.ai.gateway.domain.model.tool.ToolNameAllocator;
import cn.pear.ai.gateway.domain.repository.ApiSourceRepository;
import cn.pear.ai.gateway.infrastructure.converter.ToolPOConverter;
import cn.pear.ai.gateway.infrastructure.persistence.mapper.ApiSourceMapper;
import cn.pear.ai.gateway.infrastructure.persistence.mapper.GatewayMapper;
import cn.pear.ai.gateway.infrastructure.persistence.mapper.GatewayToolMapper;
import cn.pear.ai.gateway.infrastructure.persistence.mapper.HttpTargetMapper;
import cn.pear.ai.gateway.infrastructure.persistence.mapper.OperationTagMapper;
import cn.pear.ai.gateway.infrastructure.persistence.mapper.RequestBindingMapper;
import cn.pear.ai.gateway.infrastructure.persistence.mapper.SourceOperationMapper;
import cn.pear.ai.gateway.infrastructure.persistence.po.ApiSourcePO;
import cn.pear.ai.gateway.infrastructure.persistence.po.GatewayToolPO;
import cn.pear.ai.gateway.infrastructure.persistence.po.HttpTargetPO;
import cn.pear.ai.gateway.infrastructure.persistence.po.SourceOperationPO;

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
    private final GatewayMapper gatewayMapper;
    private final ApiSourceMapper apiSourceMapper;
    private final HttpTargetMapper httpTargetMapper;
    private final SourceOperationMapper sourceOperationMapper;
    private final OperationTagMapper operationTagMapper;
    private final RequestBindingMapper requestBindingMapper;
    private final GatewayToolMapper gatewayToolMapper;
    private final ToolPOConverter toolPOConverter;

    @Override
    public List<SourceSummary> sources(String gateway) {
        return apiSourceMapper.sources(gateway).stream()
                .map(row -> new SourceSummary(
                        row.code(), row.name(), row.status(), row.version(), row.toolCount()))
                .toList();
    }

    @Override
    public boolean setSourceStatus(String gateway, String code, int status) {
        return apiSourceMapper.setSourceStatus(gateway, code, status);
    }

    @Override
    public boolean publishIfOwned(
            long userId,
            String gateway,
            String code,
            String name,
            byte[] content,
            String baseUrl,
            OpenApiPublication publication) {
        // 锁定网关后检查来源，串行化首次发布和并发重导。
        if (gatewayMapper.ownedGatewayId(userId, gateway) == null) {
            return false;
        }
        Map<String, String> options = new HashMap<>();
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
                        .sourceOptions(toolPOConverter.json(options))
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
                        && toolPOConverter.object(existingSource.getSourceOptions()).equals(options)
                        && existingSource.getSourceName().equals(name)) {
                    republishDeletedTools(gateway, sourceId, publication.tools());
                    return true;
                }
                apiSourceMapper.updateSource(write);
            }
            publishOperations(gateway, sourceId, publication.tools());
            return true;
        } catch (DuplicateKeyException duplicate) {
            throw new BizException(INVALID_SPECIFICATION, "Conflicting publication identifiers", duplicate);
        }
    }

    /**
     * 在同一来源内按方法和区分大小写的路径匹配操作。
     *
     * @author LTWind
     * @date 2026/11/21
     */
    private record Route(String method, String path) {}

    private void republishDeletedTools(String gateway, long sourceId, List<Tool> definitions) {
        var unpublishedOperations = operationIds(sourceOperationMapper.unpublishedOperations(sourceId));
        if (unpublishedOperations.isEmpty()) {
            return;
        }
        var toolNames = new ToolNameAllocator(gatewayToolMapper.toolNames(gateway));
        for (Tool tool : definitions) {
            Long operationId = unpublishedOperations.get(new Route(tool.method(), tool.path()));
            if (operationId != null) {
                insertTool(toolPOConverter.publishedTool(gateway, operationId, tool), toolNames);
            }
        }
    }

    private void publishOperations(String gateway, long sourceId, List<Tool> definitions) {
        var toolNames = new ToolNameAllocator(gatewayToolMapper.toolNames(gateway));
        var targetIdsByBaseUrl = targetsFor(sourceId, definitions);
        var existingOperations = operationIds(sourceOperationMapper.operations(sourceId));
        sourceOperationMapper.markAbsent(sourceId);
        for (Tool tool : definitions) {
            long targetId = targetIdsByBaseUrl.get(tool.baseUrl());
            Long existingOperationId = existingOperations.get(new Route(tool.method(), tool.path()));
            boolean firstPublication = existingOperationId == null;
            long operationId = firstPublication ? newId() : existingOperationId;
            SourceOperationPO operation = toolPOConverter.operation(sourceId, targetId, operationId, tool);
            GatewayToolPO published = toolPOConverter.publishedTool(gateway, operationId, tool);
            if (firstPublication) {
                requireSameSource(sourceOperationMapper.insertOperation(operation));
                insertTool(published, toolNames);
            } else {
                requireSameSource(sourceOperationMapper.updateOperation(operation));
                if (!gatewayToolMapper.updateTool(published)) {
                    insertTool(published, toolNames);
                }
                operationTagMapper.deleteTags(operationId);
                // 更新已有操作时沿用 operationId，在同一事务内替换整组绑定，移除规范中已删除的参数。
                requestBindingMapper.deleteBindings(operationId);
            }
            if (!tool.tags().isEmpty()) {
                operationTagMapper.insertTags(toolPOConverter.tags(operationId, tool.tags()));
            }
            if (!tool.bindings().isEmpty()) {
                requestBindingMapper.insertBindings(toolPOConverter.bindings(operationId, tool.bindings()));
            }
        }
    }

    private static Map<Route, Long> operationIds(List<SourceOperationPO> operations) {
        return operations.stream()
                .collect(Collectors.toMap(
                        operation -> new Route(operation.getHttpMethod(), operation.getPathTemplate()),
                        SourceOperationPO::getOperationId));
    }

    private void insertTool(GatewayToolPO published, ToolNameAllocator toolNames) {
        published.setToolName(toolNames.reserve(published.getToolName()));
        published.setToolId(newId());
        gatewayToolMapper.insertTool(published);
    }

    private void requireSameSource(int affected) {
        if (affected != 1) {
            throw new BizException(INVALID_SPECIFICATION, "Operation target does not belong to this source");
        }
    }

    private Map<String, Long> targetsFor(long sourceId, List<Tool> definitions) {
        List<HttpTargetPO> existingTargets = httpTargetMapper.targets(sourceId);
        var existingBaseUrls = existingTargets.stream().map(HttpTargetPO::getBaseUrl).collect(Collectors.toSet());
        var missingBaseUrls =
                definitions.stream()
                        .map(Tool::baseUrl)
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
