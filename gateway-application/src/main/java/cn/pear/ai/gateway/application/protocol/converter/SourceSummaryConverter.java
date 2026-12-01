package cn.pear.ai.gateway.application.protocol.converter;

import cn.pear.ai.gateway.application.protocol.dto.SourceSummaryDTO;
import cn.pear.ai.gateway.domain.protocol.model.valobj.SourceSummary;

/** 将仓储层来源摘要转换为管理接口使用的应用层 DTO。 */
public final class SourceSummaryConverter {
    private SourceSummaryConverter() {}

    public static SourceSummaryDTO toDTO(SourceSummary source) {
        return new SourceSummaryDTO(
                source.code(), source.name(), source.status(), source.version(), source.toolCount());
    }
}
