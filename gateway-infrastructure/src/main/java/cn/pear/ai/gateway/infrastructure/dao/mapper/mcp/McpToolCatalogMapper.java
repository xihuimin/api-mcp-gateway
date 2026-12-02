package cn.pear.ai.gateway.infrastructure.dao.mapper.mcp;

import cn.pear.ai.gateway.infrastructure.dao.projection.mcp.ToolDescriptionRow;
import cn.pear.ai.gateway.infrastructure.dao.projection.mcp.ToolExecutionRow;

import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 以相同的网关和工具可用性条件查询 MCP 发现列表与执行配置。
 *
 * @author LTWind
 * @date 2026/12/01
 */
public interface McpToolCatalogMapper {
    /**
     * 读取可用工具的客户端可见字段，按工具发布名排序。
     *
     * @param gateway 限定目录范围的网关标识
     * @return 每个可用工具对应一行，没有可用工具时返回空列表
     */
    List<ToolDescriptionRow> list(@Param("gateway") String gateway);

    /**
     * 联查指定工具的下游目标和请求绑定。
     *
     * @param gateway 限定目录范围的网关标识
     * @param name 在该网关内匹配的最终工具名
     * @return 每个绑定对应一行，无绑定时保留一行工具数据，工具不可用时返回空列表
     */
    List<ToolExecutionRow> findExecution(@Param("gateway") String gateway, @Param("name") String name);
}
