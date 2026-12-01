package cn.pear.ai.gateway.domain.protocol.service;

import cn.pear.ai.gateway.domain.protocol.model.valobj.OperationPublication;
import cn.pear.ai.gateway.domain.protocol.model.valobj.OperationRoute;
import cn.pear.ai.gateway.domain.protocol.model.valobj.RegisteredOperation;
import cn.pear.ai.gateway.domain.protocol.model.valobj.ToolDefinition;
import cn.pear.ai.gateway.domain.protocol.policy.ToolNameAllocator;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class ToolPublicationService {
    public List<OperationPublication> plan(
            List<ToolDefinition> tools,
            List<RegisteredOperation> operations,
            List<String> reserved,
            boolean identical) {
        Map<OperationRoute, RegisteredOperation> existing = new HashMap<>();
        operations.forEach(op -> existing.put(new OperationRoute(op.method(), op.path()), op));
        var names = new ToolNameAllocator(reserved);
        List<OperationPublication> result = new ArrayList<>();
        for (var tool : tools) {
            var request = tool.request();
            var old = existing.get(new OperationRoute(request.method(), request.path()));
            if (identical && (old == null || old.toolId() != null)) {
                continue;
            }
            String name = old == null || old.toolId() == null ? names.reserve(tool.name()) : null;
            result.add(new OperationPublication(tool, old, name));
        }
        return List.copyOf(result);
    }
}
