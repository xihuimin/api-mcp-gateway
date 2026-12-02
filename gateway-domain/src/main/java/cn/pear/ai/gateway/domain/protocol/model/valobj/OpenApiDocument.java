package cn.pear.ai.gateway.domain.protocol.model.valobj;

import java.util.stream.Stream;

public interface OpenApiDocument {
    /** 按原文顺序读取操作。 */
    Stream<OpenApiOperation> operations();

    /** 在操作处理完毕后读取并校验文档元数据。 */
    String version();

    String fallbackBaseUrl();
}
