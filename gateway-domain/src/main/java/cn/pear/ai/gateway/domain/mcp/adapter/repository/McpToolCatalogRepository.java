package cn.pear.ai.gateway.domain.mcp.adapter.repository;

import cn.pear.ai.gateway.domain.mcp.model.valobj.ToolDescription;

import java.util.List;

/**
 * MCP 客户端的只读工具目录。发现和调用均要求网关、来源和工具已启用，操作仍在来源中，且下游目标属于该来源。
 *
 * @author LTWind
 * @date 2026/12/01
 */
public interface McpToolCatalogRepository {
    /**
     * 列出已授权网关中当前可发现的工具。
     *
     * @param gateway 本次请求已获授权的网关标识
     * @return 按发布名排序的工具描述，网关没有可用工具时返回空列表
     */
    List<ToolDescription> list(String gateway);
}
