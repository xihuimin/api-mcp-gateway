package cn.pear.ai.gateway.domain.protocol.service;

import cn.pear.ai.gateway.domain.protocol.model.aggregate.OpenApiPublication;

/**
 * 将来源文档及其工具定义发布到指定网关。
 *
 * @author LTWind
 * @date 2026/12/03
 */
public interface ToolPublicationService {
    /**
     * 发布或更新来源，相同文档和配置再次发布时恢复缺失的工具。
     *
     * @param gateway 网关标识
     * @param code 来源编码
     * @param name 来源名称
     * @param content 来源文档原始字节
     * @param baseUrl 可选的下游基础地址覆盖值
     * @param publication 已解析的发布定义
     */
    void publish(
            String gateway, String code, String name, byte[] content, String baseUrl,
            OpenApiPublication publication);
}
