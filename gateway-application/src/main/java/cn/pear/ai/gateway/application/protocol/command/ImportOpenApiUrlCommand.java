package cn.pear.ai.gateway.application.protocol.command;

/** 标识当前用户、目标来源及远程规范地址。 */
public record ImportOpenApiUrlCommand(
        long userId, String gateway, String code, String name, String url, String baseUrl) {}
