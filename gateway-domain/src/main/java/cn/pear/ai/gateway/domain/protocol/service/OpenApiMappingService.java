package cn.pear.ai.gateway.domain.protocol.service;

import cn.pear.ai.gateway.domain.protocol.model.aggregate.OpenApiPublication;
import cn.pear.ai.gateway.domain.support.exception.BizException;

/**
 * 将 OpenAPI 文档转换为网关可发布的工具定义。
 *
 * @author LTWind
 * @date 2026/12/03
 */
public interface OpenApiMappingService {
    /**
     * 解析来源文档并校验各操作的请求绑定。
     *
     * @param specification OpenAPI 文档原始字节
     * @param baseUrl 可选的下游基础地址覆盖值
     * @return 可发布的操作定义和文档元数据
     * @throws BizException 文档格式或请求定义无效
     */
    OpenApiPublication parse(byte[] specification, String baseUrl);
}
