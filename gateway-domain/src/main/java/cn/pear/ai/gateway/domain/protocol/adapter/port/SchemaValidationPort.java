package cn.pear.ai.gateway.domain.protocol.adapter.port;

import cn.pear.ai.gateway.domain.support.exception.BizException;

import java.util.Map;

/**
 * 按网关支持的 JSON Schema 方言检查待发布的工具输入约束。
 *
 * @author LTWind
 * @date 2026/12/01
 */
public interface SchemaValidationPort {
    /**
     * 验证一次导入生成的输入 Schema。
     *
     * @param schema 待发布的工具输入约束
     * @throws BizException 输入定义违反元模式时抛出
     */
    void validateDefinition(Map<String, Object> schema);
}
