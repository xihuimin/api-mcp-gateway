package cn.pear.ai.gateway.infrastructure.dao.mapper.protocol;

import cn.pear.ai.gateway.infrastructure.dao.po.protocol.ApiSourcePO;
import cn.pear.ai.gateway.infrastructure.dao.projection.protocol.SourceSummaryRow;

import java.util.List;

/**
 * 访问 mcp_api_source 及相关业务查询。
 *
 * @author LTWind
 * @date 2026/11/21
 */
public interface ApiSourceMapper {
    List<SourceSummaryRow> sources(String gateway);

    boolean setSourceStatus(String gateway, String code, int status);

    ApiSourcePO lockSource(String gateway, String code);

    void insertSource(ApiSourcePO row);

    void updateSource(ApiSourcePO row);
}
