package cn.pear.ai.gateway.domain.access.service;

import cn.pear.ai.gateway.domain.support.exception.BizException;

/**
 * 管理后台账户的初始化、登录和启用状态校验。
 *
 * @author LTWind
 * @date 2026/12/03
 */
public interface AccountAuthenticationService {
    /**
     * 按需创建后台账户，保留已有账户的密码。
     *
     * @param username 登录名
     * @param password 初始密码
     */
    void provision(String username, String password);

    /**
     * 校验登录凭据并取得账户标识。
     *
     * @param username 登录名
     * @param password 待验证的密码
     * @return 已认证账户的主键
     * @throws BizException 账户不可用或密码错误
     */
    long login(String username, String password);

    /**
     * 校验会话所属账户仍处于启用状态。
     *
     * @param userId 账户主键
     * @throws BizException 账户不存在或已停用
     */
    void requireActive(long userId);
}
