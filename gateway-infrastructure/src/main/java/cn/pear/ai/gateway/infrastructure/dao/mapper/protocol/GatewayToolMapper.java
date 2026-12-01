package cn.pear.ai.gateway.infrastructure.dao.mapper.protocol;

import cn.pear.ai.gateway.infrastructure.dao.po.protocol.GatewayToolPO;
import cn.pear.ai.gateway.infrastructure.dao.projection.protocol.ToolDetailRow;
import cn.pear.ai.gateway.infrastructure.dao.projection.protocol.ToolSummaryRow;

import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 访问 mcp_gateway_tool 及相关业务查询。
 *
 * @author LTWind
 * @date 2026/11/21
 */
public interface GatewayToolMapper {
    List<ToolSummaryRow> tools(String gateway);

    /** 读取当前网关所有已分配的名称，包含已停用或从规范移除的工具。 */
    List<String> toolNames(String gateway);

    ToolDetailRow detail(@Param("gateway") String gateway, @Param("toolId") long toolId);

    boolean setToolStatus(String gateway, long toolId, int status);

    boolean deleteTool(@Param("gateway") String gateway, @Param("toolId") long toolId);

    void insertTool(GatewayToolPO row);

    boolean updateTool(GatewayToolPO row);
}
