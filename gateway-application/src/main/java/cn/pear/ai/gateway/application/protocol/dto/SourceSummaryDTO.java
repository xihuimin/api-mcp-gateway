package cn.pear.ai.gateway.application.protocol.dto;

import cn.pear.ai.gateway.domain.protocol.model.valobj.SourceSummary;

/** 管理端展示的来源状态、版本和已发布工具数。 */
public record SourceSummaryDTO(String code, String name, int status, int version, long toolCount) {
    public static SourceSummaryDTO from(SourceSummary source) {
        return new SourceSummaryDTO(
                source.code(), source.name(), source.status(), source.version(), source.toolCount());
    }
}
