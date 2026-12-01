package cn.pear.ai.gateway.domain.access.model.valobj;

/**
 * 登录时校验的账户标识与密码摘要。
 *
 * @author LTWind
 * @date 2026/11/21
 */
public record AccountCredentials(long id, String passwordHash) {}
