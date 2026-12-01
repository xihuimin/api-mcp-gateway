package cn.pear.ai.gateway.application.protocol.dto;

/** 管理端展示的来源状态、版本和已发布工具数。 */
public record SourceSummaryDTO(String code, String name, int status, int version, long toolCount) {}
