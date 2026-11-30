package cn.pear.ai.gateway.application.dto;

import java.util.Map;

/**
 * 表示工具列表接口对外返回的工具定义。
 *
 * @param inputSchema 描述工具输入参数及必填约束的 JSON Schema 对象
 *
 * @author LTWind
 * @date 2026/11/20
 */
public record ToolDTO(String name, String description, Map<String, Object> inputSchema) {}
