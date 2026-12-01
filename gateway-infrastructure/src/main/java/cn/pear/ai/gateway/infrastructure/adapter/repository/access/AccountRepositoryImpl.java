package cn.pear.ai.gateway.infrastructure.adapter.repository.access;

import cn.pear.ai.gateway.domain.access.adapter.repository.AccountRepository;
import cn.pear.ai.gateway.domain.access.model.valobj.AccountCredentials;
import cn.pear.ai.gateway.infrastructure.dao.mapper.access.UserMapper;
import cn.pear.ai.gateway.infrastructure.dao.po.access.UserPO;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Repository;

import java.util.Optional;

/**
 * 管理账户和密码凭据。
 *
 * @author LTWind
 * @date 2026/11/21
 */
@Repository
@RequiredArgsConstructor
public class AccountRepositoryImpl implements AccountRepository {
    private final UserMapper userMapper;

    @Override
    public Optional<AccountCredentials> account(String username) {
        UserPO row = userMapper.account(username);
        return Optional.ofNullable(row)
                .map(user -> new AccountCredentials(user.getId(), user.getPasswordHash()));
    }

    @Override
    public boolean active(long userId) {
        return userMapper.active(userId);
    }

    @Override
    public void createAccount(String username, String hash) {
        userMapper.createAccount(UserPO.builder().username(username).passwordHash(hash).build());
    }
}
