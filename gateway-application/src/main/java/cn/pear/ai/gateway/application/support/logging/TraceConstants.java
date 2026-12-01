package cn.pear.ai.gateway.application.support.logging;

/**
 * 关联请求日志和工具调用审计的 MDC 键。
 *
 * @author LTWind
 * @date 2026/11/26
 */
public final class TraceConstants {
    public static final String TRACE_ID_MDC_KEY = "traceId";

    private TraceConstants() {}
}
