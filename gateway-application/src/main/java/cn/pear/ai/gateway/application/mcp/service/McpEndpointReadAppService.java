package cn.pear.ai.gateway.application.mcp.service;

import cn.pear.ai.gateway.domain.mcp.model.valobj.CatalogEndpoint;
import cn.pear.ai.gateway.domain.mcp.model.valobj.CatalogEndpointDetail;
import cn.pear.ai.gateway.domain.mcp.model.valobj.EndpointSearch;
import cn.pear.ai.gateway.domain.mcp.model.valobj.McpClientIdentity;
import cn.pear.ai.gateway.domain.protocol.model.valobj.ToolExecution;
import cn.pear.ai.gateway.domain.support.exception.BizException;

import java.util.List;
import java.util.Optional;

/**
 * 在同一数据库快照中校验调用方的当前授权并读取业务端点。
 *
 * @author LTWind
 * @date 2026/12/03
 */
public interface McpEndpointReadAppService {
    /**
     * 列出含可用端点的来源代码。
     *
     * @param client 传输入口已鉴权的请求身份
     * @return 按代码排序的可访问来源
     * @throws BizException 凭据失效或目标网关未获授权
     */
    List<String> listSources(McpClientIdentity client);

    /**
     * 按条件及游标读取端点摘要。
     *
     * @param client 传输入口已鉴权的请求身份
     * @param search 本页的筛选条件、起点和页大小
     * @return 至多一页加一个摘要，用于判断续页
     * @throws BizException 凭据失效或目标网关未获授权
     */
    List<CatalogEndpoint> search(McpClientIdentity client, EndpointSearch search);

    /**
     * 读取端点的公开定义。
     *
     * @param client 传输入口已鉴权的请求身份
     * @param endpointId 当前请求指定的端点 ID
     * @return 端点详情，端点不可用时为空
     * @throws BizException 凭据失效或目标网关未获授权
     */
    Optional<CatalogEndpointDetail> getDetail(McpClientIdentity client, long endpointId);

    /**
     * 在扣额后读取单次执行所需的定义。
     *
     * @param client 传输入口已鉴权的请求身份
     * @param endpointId 当前请求指定的端点 ID
     * @return 已发布的执行快照，端点不可用时为空
     * @throws BizException 凭据失效或目标网关未获授权
     */
    Optional<ToolExecution> getExecution(McpClientIdentity client, long endpointId);
}
