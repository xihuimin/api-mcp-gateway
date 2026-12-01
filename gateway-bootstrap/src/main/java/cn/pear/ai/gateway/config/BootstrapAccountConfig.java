package cn.pear.ai.gateway.config;

import cn.pear.ai.gateway.application.access.service.AccessAppService;

import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 由部署者显式提供初始账户，服务不附带默认密码。
 *
 * @author LTWind
 * @date 2026/11/21
 */
@Configuration
public class BootstrapAccountConfig {
    @Bean
    SmartInitializingSingleton initialAccount(
            AccessAppService accessAppService, BootstrapAccountProperties bootstrapAccountProperties) {
        // 先写入初始账户，再由容器启动 HTTP 监听。
        return () -> {
            String username = bootstrapAccountProperties.getUsername();
            String password = bootstrapAccountProperties.getPassword();
            if (username != null
                    && !username.isBlank()
                    && password != null
                    && !password.isBlank()) {
                accessAppService.provision(username, password);
            }
        };
    }
}
