package cn.pear.ai.gateway.domain.support.adapter.port;

/** 从远程文档地址读取 OpenAPI 原文。 */
public interface OpenApiSourceGateway {
    byte[] fetch(String url);
}
