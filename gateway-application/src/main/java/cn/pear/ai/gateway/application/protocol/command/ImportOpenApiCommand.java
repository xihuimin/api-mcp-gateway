package cn.pear.ai.gateway.application.protocol.command;

/**
 * 标识当前用户、目标来源及调用方上传的原始字节。
 *
 * @author LTWind
 * @date 2026/11/20
 */
public record ImportOpenApiCommand(
        long userId,
        String gateway,
        String code,
        String name,
        byte[] specification,
        String baseUrl) {}
