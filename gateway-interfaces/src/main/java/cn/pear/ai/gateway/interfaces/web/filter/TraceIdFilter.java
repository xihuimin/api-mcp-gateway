package cn.pear.ai.gateway.interfaces.web.filter;

import static cn.pear.ai.gateway.application.support.logging.TraceConstants.TRACE_ID_MDC_KEY;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.slf4j.MDC;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.UUID;

/**
 * 为每个 HTTP 请求生成服务端日志和审计使用的追踪标识。
 *
 * @author LTWind
 * @date 2026/11/20
 */
@Component
public class TraceIdFilter extends OncePerRequestFilter {

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        try (MDC.MDCCloseable ignored = MDC.putCloseable(TRACE_ID_MDC_KEY, UUID.randomUUID().toString())) {
            chain.doFilter(request, response);
        }
    }
}
