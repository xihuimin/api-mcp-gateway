package cn.pear.ai.gateway.domain.mcp.adapter.repository;

import cn.pear.ai.gateway.domain.mcp.model.valobj.CatalogEndpoint;
import cn.pear.ai.gateway.domain.mcp.model.valobj.CatalogEndpointDetail;
import cn.pear.ai.gateway.domain.mcp.model.valobj.EndpointSearch;

import java.util.List;
import java.util.Optional;

/**
 * MCP 客户端的只读工具目录。发现和调用均要求网关、来源和工具已启用，操作仍在来源中，且下游目标属于该来源。
 *
 * @author LTWind
 * @date 2026/12/01
 */
public interface McpToolCatalogRepository {
    /**
     * 列出至少有一个可用端点的来源。
     *
     * @param gateway 本次请求已获授权的网关标识
     * @return 按来源代码排序的列表
     */
    List<String> sources(String gateway);

    /**
     * 在当前可见范围内按端点 ID 升序读取一页。
     *
     * @param gateway 本次请求已获授权的网关标识
     * @param search 来源、关键字、标签、分页起点及请求页大小
     * @return 至多 limit + 1 个摘要，额外一项用于判定是否有下一页
     */
    List<CatalogEndpoint> search(String gateway, EndpointSearch search);

    /**
     * 读取已发布端点的公开输入和响应定义。
     *
     * @param gateway 本次请求已获授权的网关标识
     * @param endpointId 稳定的发布标识
     * @return 端点详情，或在不可用时返回空
     */
    Optional<CatalogEndpointDetail> detail(String gateway, long endpointId);
}
