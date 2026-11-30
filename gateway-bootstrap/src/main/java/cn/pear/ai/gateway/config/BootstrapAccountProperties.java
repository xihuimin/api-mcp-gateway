package cn.pear.ai.gateway.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 部署者提供的初始管理账户凭据。
 *
 * @author LTWind
 * @date 2026/11/26
 */
@ConfigurationProperties("gateway.bootstrap")
public final class BootstrapAccountProperties {
    private final String username;
    private final String password;

    public BootstrapAccountProperties(String username, String password) {
        this.username = username;
        this.password = password;
    }

    public String getUsername() {
        return username;
    }

    public String getPassword() {
        return password;
    }
}
