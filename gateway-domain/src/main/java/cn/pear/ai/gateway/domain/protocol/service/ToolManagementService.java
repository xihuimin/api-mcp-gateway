package cn.pear.ai.gateway.domain.protocol.service;

import cn.pear.ai.gateway.domain.protocol.model.valobj.OpenApiOriginalOperation;
import cn.pear.ai.gateway.domain.protocol.model.valobj.SourceSummary;
import cn.pear.ai.gateway.domain.protocol.model.valobj.StoredToolDetail;
import cn.pear.ai.gateway.domain.protocol.model.valobj.ToolSummary;
import cn.pear.ai.gateway.domain.support.exception.BizException;
import cn.pear.ai.gateway.domain.support.model.valobj.EnableStatusEnum;

import java.util.List;
import java.util.Optional;

/**
 * 管理指定网关的工具与 API 来源。
 *
 * @author LTWind
 * @date 2026/12/03
 */
public interface ToolManagementService {
    /**
     * 查询网关的 API 来源。
     *
     * @param gateway 网关标识
     * @return 来源摘要列表
     */
    List<SourceSummary> sources(String gateway);

    /**
     * 查询网关已发布的工具。
     *
     * @param gateway 网关标识
     * @return 工具摘要列表
     */
    List<ToolSummary> tools(String gateway);

    /**
     * 按网关和工具标识读取管理详情。
     *
     * @param gateway 网关标识
     * @param toolId 工具标识
     * @return 工具和来源详情
     * @throws BizException 网关内找不到该工具
     */
    StoredToolDetail detail(String gateway, long toolId);

    /**
     * 在来源原文中定位工具对应的操作。
     *
     * @param detail 含来源原文、请求方法和路径的工具详情
     * @return 原始操作，未找到时为空
     */
    Optional<OpenApiOriginalOperation> originalOperation(StoredToolDetail detail);

    /**
     * 删除网关内指定工具的发布记录。
     *
     * @param gateway 网关标识
     * @param toolId 工具标识
     * @throws BizException 网关内找不到该工具
     */
    void deleteTool(String gateway, long toolId);

    /**
     * 设置工具的人工启用状态。
     *
     * @param gateway 网关标识
     * @param toolId 工具标识
     * @param status 目标启用状态
     * @throws BizException 找不到可更新的网关工具
     */
    void setToolStatus(String gateway, long toolId, EnableStatusEnum status);

    /**
     * 设置网关内指定来源的启用状态。
     *
     * @param gateway 网关标识
     * @param sourceCode 来源编码
     * @param status 目标启用状态
     * @throws BizException 找不到可更新的网关来源
     */
    void setSourceStatus(String gateway, String sourceCode, EnableStatusEnum status);
}
