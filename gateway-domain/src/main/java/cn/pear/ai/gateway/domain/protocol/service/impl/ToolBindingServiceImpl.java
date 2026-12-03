package cn.pear.ai.gateway.domain.protocol.service.impl;

import cn.pear.ai.gateway.domain.protocol.adapter.port.ToolRequestMapper;
import cn.pear.ai.gateway.domain.protocol.adapter.repository.ToolExecutionRepository;
import cn.pear.ai.gateway.domain.protocol.model.valobj.ToolExecution;
import cn.pear.ai.gateway.domain.protocol.model.valobj.ToolRequestDefinition;
import cn.pear.ai.gateway.domain.protocol.service.ToolBindingService;
import cn.pear.ai.gateway.domain.support.model.valobj.BoundHttpRequest;

import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.Optional;

/**
 * 读取可执行的工具定义，按发布时的 Schema 和绑定规则构造下游请求。
 *
 * @author LTWind
 * @date 2026/12/02
 */
@Service
public class ToolBindingServiceImpl implements ToolBindingService {
    private final ToolExecutionRepository toolExecutionRepository;
    private final ToolRequestMapper toolRequestMapper;

    public ToolBindingServiceImpl(ToolExecutionRepository toolExecutionRepository, ToolRequestMapper toolRequestMapper) {
        this.toolExecutionRepository = toolExecutionRepository;
        this.toolRequestMapper = toolRequestMapper;
    }

    @Override
    public Optional<ToolExecution> findExecution(String gateway, long endpointId) {
        return toolExecutionRepository.findExecution(gateway, endpointId);
    }

    @Override
    public BoundHttpRequest bind(ToolRequestDefinition definition, Map<String, Object> arguments) {
        return toolRequestMapper.bind(definition, arguments);
    }
}
