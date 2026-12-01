package cn.pear.ai.gateway.domain.protocol.model.valobj;

/**
 * 工具参数在下游 HTTP 请求中的绑定位置。
 *
 * @author LTWind
 * @date 2026/11/23
 */
public enum ToolBindingLocationEnum {
    /** 替换 HTTP 路径中的模板变量。 */
    PATH,
    /** 作为 HTTP 查询参数。 */
    QUERY,
    /** 作为 HTTP 请求头。 */
    HEADER,
    /** 作为 HTTP 请求的 Cookie。 */
    COOKIE,
    /** 作为 HTTP 请求正文。 */
    BODY
}
