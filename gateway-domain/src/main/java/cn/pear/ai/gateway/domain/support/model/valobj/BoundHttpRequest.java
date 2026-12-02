package cn.pear.ai.gateway.domain.support.model.valobj;

import java.net.URI;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * 已按协议映射的下游 HTTP 请求。
 *
 * @param method HTTP 方法
 * @param uri 编码后的绝对地址
 * @param headers 保留重复值与顺序的普通请求头
 * @param body 已序列化的 JSON 正文，未绑定时为空
 * @param invalidFields 从下游问题报告中提取可公开的字段路径，未绑定正文时为空
 *
 * @author LTWind
 * @date 2026/12/01
 */
public record BoundHttpRequest(String method, URI uri, List<Map.Entry<String, String>> headers,
        String body, Function<byte[], List<String>> invalidFields) {
    public BoundHttpRequest {
        headers = List.copyOf(headers);
    }

    @Override
    public String toString() {
        return "BoundHttpRequest[method=" + method + "]";
    }
}
