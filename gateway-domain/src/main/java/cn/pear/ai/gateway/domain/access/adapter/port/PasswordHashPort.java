package cn.pear.ai.gateway.domain.access.adapter.port;

public interface PasswordHashPort {
    String create(String password);

    boolean matches(String password, String encoded);
}
