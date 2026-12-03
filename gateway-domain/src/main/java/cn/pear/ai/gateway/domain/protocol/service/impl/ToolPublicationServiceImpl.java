package cn.pear.ai.gateway.domain.protocol.service.impl;

import cn.pear.ai.gateway.domain.protocol.adapter.repository.ApiSourceRepository;
import cn.pear.ai.gateway.domain.protocol.model.aggregate.OpenApiPublication;
import cn.pear.ai.gateway.domain.protocol.model.valobj.OperationPublication;
import cn.pear.ai.gateway.domain.protocol.model.valobj.OperationRoute;
import cn.pear.ai.gateway.domain.protocol.model.valobj.RegisteredOperation;
import cn.pear.ai.gateway.domain.protocol.model.valobj.SourcePublication;
import cn.pear.ai.gateway.domain.protocol.model.valobj.ToolDefinition;
import cn.pear.ai.gateway.domain.protocol.policy.ToolNameAllocator;
import cn.pear.ai.gateway.domain.protocol.service.ToolPublicationService;
import org.springframework.stereotype.Service;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 按来源内容及配置的变化更新操作，保留已有路由的工具标识。
 *
 * @author LTWind
 * @date 2026/12/03
 */
@Service
public class ToolPublicationServiceImpl implements ToolPublicationService {
    private final ApiSourceRepository apiSourceRepository;

    public ToolPublicationServiceImpl(ApiSourceRepository apiSourceRepository) {
        this.apiSourceRepository = apiSourceRepository;
    }

    @Override
    public void publish(
            String gateway, String code, String name, byte[] content, String baseUrl,
            OpenApiPublication publication) {
        Map<String, Object> options = new HashMap<>();
        if (baseUrl != null) {
            options.put("baseUrl", baseUrl);
        } else if (publication.fallbackBaseUrl() != null) {
            options.put("fallbackBaseUrl", publication.fallbackBaseUrl());
        }
        byte[] hash = sha256(content);
        var write = new SourcePublication(
                gateway, code, name, publication.formatVersion(), content, hash, options);
        var existing = apiSourceRepository.lockSource(gateway, code);
        long sourceId;
        boolean restoreOnly = false;
        if (existing.isEmpty()) {
            sourceId = apiSourceRepository.insertSource(write);
        } else {
            var source = existing.orElseThrow();
            sourceId = source.sourceId();
            restoreOnly = Arrays.equals(source.contentHash(), hash)
                    && source.options().equals(options)
                    && source.name().equals(name);
            if (!restoreOnly) {
                apiSourceRepository.updateSource(write);
            }
        }

        var stored = apiSourceRepository.registeredOperations(sourceId, restoreOnly);
        if (restoreOnly && stored.isEmpty()) {
            return;
        }
        var changes = plan(publication.tools(), stored, apiSourceRepository.toolNames(gateway), restoreOnly);
        apiSourceRepository.saveOperations(gateway, sourceId, changes, restoreOnly);
    }

    private static byte[] sha256(byte[] bytes) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(bytes);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private List<OperationPublication> plan(
            List<ToolDefinition> definitions,
            List<RegisteredOperation> stored,
            List<String> occupiedNames,
            boolean restoreOnly) {
        Map<OperationRoute, RegisteredOperation> routes = new HashMap<>();
        stored.forEach(operation -> routes.put(new OperationRoute(operation.method(), operation.path()), operation));
        var names = new ToolNameAllocator(occupiedNames);
        List<OperationPublication> changes = new ArrayList<>();
        for (var tool : definitions) {
            var request = tool.request();
            var previous = routes.get(new OperationRoute(request.method(), request.path()));
            if (restoreOnly && (previous == null || previous.toolId() != null)) {
                continue;
            }
            String newToolName = previous == null || previous.toolId() == null ? names.reserve(tool.name()) : null;
            changes.add(new OperationPublication(tool, previous, newToolName));
        }
        return List.copyOf(changes);
    }
}
