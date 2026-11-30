package cn.pear.ai.gateway.application.command;

import java.util.Map;

/**
 * 携带调用已注册工具所需的信息。
 *
 * @param name 已注册的工具名称，与导入时的 {@code operationId} 一致
 * @param arguments 调用方传入的查询参数，键为工具声明的参数名
 *
 * @author LTWind
 * @date 2026/11/20
 */
public record CallToolCommand(String name, Map<String, Object> arguments) {}
