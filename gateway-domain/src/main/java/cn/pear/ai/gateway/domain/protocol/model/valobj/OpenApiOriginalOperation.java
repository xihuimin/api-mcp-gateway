package cn.pear.ai.gateway.domain.protocol.model.valobj;

import java.util.List;
import java.util.Map;

/**
 * 从来源原文读取的操作和路径级参数。
 *
 * @param operation 未改写的 OpenAPI 操作字段
 * @param pathParameters 路径层级声明的参数
 * @author LTWind
 * @date 2026/11/22
 */
public record OpenApiOriginalOperation(Map<String, Object> operation, List<Map<String, Object>> pathParameters) {}
