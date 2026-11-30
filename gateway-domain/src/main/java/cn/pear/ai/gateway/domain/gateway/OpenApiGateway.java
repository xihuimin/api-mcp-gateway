package cn.pear.ai.gateway.domain.gateway;

import cn.pear.ai.gateway.domain.model.source.OpenApiOriginalOperation;
import cn.pear.ai.gateway.domain.model.source.OpenApiPublication;

import java.util.Optional;

/**
 * 将上传原文解析为可原子发布的定义。
 *
 * @author LTWind
 * @date 2026/11/20
 */
public interface OpenApiGateway {
    /**
     * 解析原文并生成可发布的工具。
     *
     * @param specification 上传原文的字节
     * @param baseUrl 可选的基础地址覆盖值
     * @return 本次解析的可发布定义
     * @throws IllegalArgumentException 格式、引用或请求绑定无效
     */
    OpenApiPublication parse(byte[] specification, String baseUrl);

    /** 从来源原文定位操作与路径级参数，保留原始字段。 */
    Optional<OpenApiOriginalOperation> originalOperation(byte[] specification, String method, String path);
}
