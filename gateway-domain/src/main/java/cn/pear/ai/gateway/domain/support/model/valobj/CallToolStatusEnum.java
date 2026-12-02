package cn.pear.ai.gateway.domain.support.model.valobj;

/**
 * 区分工具调用结果的类型。
 *
 * @author LTWind
 * @date 2026/11/20
 */
public enum CallToolStatusEnum {
    /** 工具调用成功。 */
    SUCCESS,

    /** 调用参数不符合工具输入约束。 */
    INVALID_ARGUMENTS,

    /** 请求的工具未注册。 */
    UNKNOWN_TOOL,

    /** API Key 的调用额度耗尽。 */
    RATE_LIMITED,

    /** 工具可用但网关暂时拒绝执行。 */
    CALL_BLOCKED,

    /** 下游接口调用失败。 */
    DOWNSTREAM_ERROR
}
