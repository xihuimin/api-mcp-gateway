package cn.pear.ai.gateway.domain.protocol.adapter.repository;

import cn.pear.ai.gateway.domain.protocol.model.valobj.ToolExecution;

import java.util.Optional;

/** 按已授权网关和端点 ID读取可执行工具的请求定义。 */
public interface ToolExecutionRepository {
    Optional<ToolExecution> findExecution(String gateway, long endpointId);
}
