package cn.pear.ai.gateway.application.mcp.service.impl;

import cn.pear.ai.gateway.application.mcp.service.ToolExecutionAppService;
import cn.pear.ai.gateway.domain.mcp.model.valobj.ToolExecution;
import cn.pear.ai.gateway.domain.protocol.adapter.port.ToolRequestMapper;
import cn.pear.ai.gateway.domain.support.adapter.port.DownstreamHttpPort;
import cn.pear.ai.gateway.domain.support.model.valobj.DownstreamResult;

import org.springframework.stereotype.Service;

import java.util.Map;

@Service
public class ToolExecutionAppServiceImpl implements ToolExecutionAppService {
    private final ToolRequestMapper mapper;
    private final DownstreamHttpPort http;

    public ToolExecutionAppServiceImpl(
            ToolRequestMapper mapper, DownstreamHttpPort http) {
        this.mapper = mapper;
        this.http = http;
    }

    public DownstreamResult invoke(
            ToolExecution execution, Map<String, Object> arguments) {
        var definition = execution.request();
        mapper.validate(definition, arguments);
        var request = mapper.bind(definition, arguments);
        return http.send(execution.sourceId(), request);
    }
}
