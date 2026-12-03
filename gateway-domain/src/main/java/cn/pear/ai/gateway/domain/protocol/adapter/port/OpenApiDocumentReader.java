package cn.pear.ai.gateway.domain.protocol.adapter.port;

import cn.pear.ai.gateway.domain.protocol.model.valobj.OpenApiDocument;
import cn.pear.ai.gateway.domain.protocol.model.valobj.OpenApiOriginalOperation;

import java.util.Map;
import java.util.Optional;

/**
 * 将上传原文解析为可原子发布的定义。
 *
 * @author LTWind
 * @date 2026/11/20
 */
public interface OpenApiDocumentReader {
    /**
     * 解析原文并提取 OpenAPI 操作。
     *
     * @param specification 上传原文的字节
     * @param baseUrl 可选的基础地址覆盖值
     * @return 本次解析的操作与文档元数据
     * @throws IllegalArgumentException 格式、引用或请求绑定无效
     */
    OpenApiDocument read(byte[] specification, String baseUrl);

    /**
     * 从规范中的当前操作提取响应摘要。
     *
     * @param specification 来源原文
     * @param method HTTP 方法
     * @param path 路径模板
     * @return 按状态码索引的媒体类型与响应结构摘要，未声明时返回空映射
     */
    Map<String, Object> responseSummary(byte[] specification, String method, String path);

    /** 从来源原文定位操作与路径级参数，保留原始字段。 */
    Optional<OpenApiOriginalOperation> originalOperation(
            byte[] specification, String method, String path);
}
