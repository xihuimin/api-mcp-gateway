package cn.pear.ai.gateway.domain.support.model.valobj;

/**
 * 工具调用的审计状态。枚举名称是数据库和日志使用的稳定值。
 *
 * @author LTWind
 * @date 2026/11/26
 */
public enum ToolCallAuditStatusEnum {
    /** 工具调用成功。 */
    SUCCESS,
    /** 下游执行失败。 */
    FAILED,
    /** API Key 已达到小时额度。 */
    RATE_LIMITED,
    /** 网关拦截了工具调用。 */
    BLOCKED
}
