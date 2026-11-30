package cn.pear.ai.gateway.domain.gateway;

import cn.pear.ai.gateway.domain.model.tool.DownstreamResult;
import cn.pear.ai.gateway.domain.model.tool.Tool;

import java.util.Map;

/**
 * 根据已发布的输入定义与绑定执行下游请求。
 *
 * @author LTWind
 * @date 2026/11/20
 */
public interface DownstreamGateway {
    /**
     * 校验实参并调用已发布的下游目标。
     *
     * @param sourceId 已发布工具所属的规范来源 ID
     * @param tool 待执行的已发布工具定义
     * @param arguments 调用方提供的 MCP 参数
     * @return 执行结果和可取得的下游状态码
     * @throws IllegalArgumentException 参数不符合已发布的输入约束
     */
    DownstreamResult invoke(long sourceId, Tool tool, Map<String, Object> arguments);
}
