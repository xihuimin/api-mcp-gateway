package cn.pear.ai.gateway.domain.access.adapter.repository;

import cn.pear.ai.gateway.domain.access.model.valobj.AccountCredentials;

import java.util.Optional;

/**
 * 管理账户和密码凭据。
 *
 * @author LTWind
 * @date 2026/11/21
 */
public interface AccountRepository {
    /**
     * 查询启用账户的登录凭据。
     *
     * @param username 管理端登录名
     * @return 启用账户，未匹配时为空
     */
    Optional<AccountCredentials> account(String username);

    /**
     * 检查账户是否启用。
     *
     * @param userId 当前用户的记录主键
     * @return 账户存在且已启用时返回 true
     */
    boolean active(long userId);

    /**
     * 初始化账户，保留已有密码。
     *
     * @param username 管理端登录名
     * @param hash 带随机盐的密码哈希
     */
    void createAccount(String username, String hash);
}
