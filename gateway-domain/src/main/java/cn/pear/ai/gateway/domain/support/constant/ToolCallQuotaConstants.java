package cn.pear.ai.gateway.domain.support.constant;

/**
 * API Key 工具调用额度的取值约束。
 *
 * @author LTWind
 * @date 2026/11/26
 */
public final class ToolCallQuotaConstants {
    /** 与数据库的无符号 INT 额度列上限一致。 */
    public static final long MAX_RATE_LIMIT_PER_HOUR = 4_294_967_295L;

    private ToolCallQuotaConstants() {}
}
