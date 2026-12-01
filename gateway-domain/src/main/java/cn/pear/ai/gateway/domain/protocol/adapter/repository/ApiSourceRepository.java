package cn.pear.ai.gateway.domain.protocol.adapter.repository;

import cn.pear.ai.gateway.domain.protocol.model.aggregate.OpenApiPublication;
import cn.pear.ai.gateway.domain.protocol.model.valobj.SourceSummary;

import java.util.List;

/**
 * 管理来源原文、发布和重导。
 *
 * @author LTWind
 * @date 2026/11/21
 */
public interface ApiSourceRepository {
    /**
     * 查询网关拥有的来源。
     *
     * @param gateway 目标网关标识
     * @return 目标网关的来源摘要
     */
    List<SourceSummary> sources(String gateway);

    /**
     * 更新来源状态和版本。
     *
     * @param gateway 目标网关标识
     * @param code 网关内稳定的来源编码
     * @param status 启用状态，1 表示启用
     * @return 找到来源并更新状态及版本时返回 true
     */
    boolean setSourceStatus(String gateway, String code, int status);

    /**
     * 在用户拥有的网关中原子发布来源及其工具定义。
     *
     * @param gateway 目标网关标识
     * @param code 网关内稳定的来源编码
     * @param name 当前来源、工具或凭据的名称
     * @param content 未经改写的规范原文
     * @param baseUrl 可选的基础地址覆盖值
     * @param publication 在事务外完成校验的发布定义
     */
    void publish(
            String gateway,
            String code,
            String name,
            byte[] content,
            String baseUrl,
            OpenApiPublication publication);
}
