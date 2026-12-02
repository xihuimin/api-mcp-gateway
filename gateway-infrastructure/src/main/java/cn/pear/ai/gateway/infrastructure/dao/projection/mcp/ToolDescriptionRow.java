package cn.pear.ai.gateway.infrastructure.dao.projection.mcp;

/**
 * MCP 工具发现查询的一行结果，对应一个可用的已发布工具。
 *
 * @param name 网关内唯一的最终工具名，客户端使用该名称发起调用
 * @param description 对客户端生效的描述
 * @param inputSchema 发布时保存的输入 JSON Schema 文本
 *
 * @author LTWind
 * @date 2026/12/01
 */
public record ToolDescriptionRow(String name, String description, String inputSchema) {}
