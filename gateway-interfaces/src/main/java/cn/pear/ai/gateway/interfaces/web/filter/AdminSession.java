package cn.pear.ai.gateway.interfaces.web.filter;

import cn.pear.ai.gateway.application.access.service.AccessAppService;
import cn.pear.ai.gateway.domain.support.constant.BizErrorCodeEnum;
import cn.pear.ai.gateway.domain.support.exception.BizException;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * 将管理会话绑定的有效用户标识传入管理接口。
 *
 * @author LTWind
 * @date 2026/11/21
 */
@Configuration
public class AdminSession implements WebMvcConfigurer, HandlerInterceptor {
    public static final String USER_ID_ATTRIBUTE = "adminUserId";
    private final AccessAppService accessAppService;

    public AdminSession(AccessAppService accessAppService) {
        this.accessAppService = accessAppService;
    }

    public static void login(HttpServletRequest request, long userId) {
        logout(request);
        request.getSession(true).setAttribute(USER_ID_ATTRIBUTE, userId);
    }

    public static void logout(HttpServletRequest request) {
        var session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(this)
                .addPathPatterns("/admin/**")
                .excludePathPatterns("/admin/login");
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        var session = request.getSession(false);
        if (session == null || !(session.getAttribute(USER_ID_ATTRIBUTE) instanceof Long userId)) {
            throw new BizException(BizErrorCodeEnum.UNAUTHENTICATED);
        }
        accessAppService.requireActive(userId);
        request.setAttribute(USER_ID_ATTRIBUTE, userId);
        return true;
    }
}
