package cn.pear.ai.gateway.infrastructure.dao.mapper.support;

import cn.pear.ai.gateway.infrastructure.dao.po.support.ToolCallLogPO;

/**
 * 访问 mcp_tool_call_log 及相关业务查询。
 *
 * @author LTWind
 * @date 2026/11/21
 */
public interface ToolCallLogMapper {
    void audit(ToolCallLogPO row);
}
