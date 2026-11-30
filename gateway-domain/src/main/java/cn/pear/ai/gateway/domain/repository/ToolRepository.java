package cn.pear.ai.gateway.domain.repository;

import cn.pear.ai.gateway.domain.model.tool.StoredToolDetail;
import cn.pear.ai.gateway.domain.model.tool.ToolDescription;
import cn.pear.ai.gateway.domain.model.tool.ToolExecution;
import cn.pear.ai.gateway.domain.model.tool.ToolSummary;

import java.util.List;
import java.util.Optional;

/**
 * 管理已发布工具及调用配置。
 *
 * @author LTWind
 * @date 2026/11/21
 */
public interface ToolRepository {
    /**
     * 查询网关的工具管理清单。
     *
     * @param gateway 目标网关标识
     * @return 网关工具的管理摘要
     */
    List<ToolSummary> tools(String gateway);

    /** 按网关和稳定标识查询工具，包括已停用或已从来源移除的工具。 */
    Optional<StoredToolDetail> detail(String gateway, long toolId);

    /**
     * 设置网关内工具的人工启用状态。
     *
     * @param gateway 目标网关标识
     * @param toolId 稳定的工具业务标识
     * @param status 启用状态，1 表示启用
     * @return 更新工具记录时返回 true
     */
    boolean setToolStatus(String gateway, long toolId, int status);

    /** 删除网关内指定工具的发布记录。 */
    boolean deleteTool(String gateway, long toolId);

    /**
     * 发现目标网关当前有效的工具。
     *
     * @param gateway 目标网关标识
     * @return 客户端可发现的工具描述
     */
    List<ToolDescription> list(String gateway);

    /**
     * 在授权网关中按名称定位已发布工具。
     *
     * @param gateway 目标网关标识
     * @param name 已发布的工具名
     * @return 完整执行配置，工具不可用时为空
     */
    Optional<ToolExecution> find(String gateway, String name);
}
