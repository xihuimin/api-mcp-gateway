package cn.pear.ai.gateway.infrastructure.dao.mapper.access;

import cn.pear.ai.gateway.infrastructure.dao.po.access.UserPO;

/**
 * 访问 mcp_user 及相关业务查询。
 *
 * @author LTWind
 * @date 2026/11/21
 */
public interface UserMapper {
    UserPO account(String username);

    void createAccount(UserPO row);

    boolean active(long userId);
}
