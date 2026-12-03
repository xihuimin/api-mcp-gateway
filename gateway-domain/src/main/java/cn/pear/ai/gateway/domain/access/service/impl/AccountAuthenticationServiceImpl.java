package cn.pear.ai.gateway.domain.access.service.impl;

import static cn.pear.ai.gateway.domain.support.constant.BizErrorCodeEnum.UNAUTHENTICATED;

import cn.pear.ai.gateway.domain.access.adapter.port.PasswordHashPort;
import cn.pear.ai.gateway.domain.access.adapter.repository.AccountRepository;
import cn.pear.ai.gateway.domain.access.service.AccountAuthenticationService;
import cn.pear.ai.gateway.domain.support.exception.BizException;
import org.springframework.stereotype.Service;

/**
 * 通过账户仓储和密码散列端口校验后台账户身份。
 *
 * @author LTWind
 * @date 2026/12/03
 */
@Service
public class AccountAuthenticationServiceImpl implements AccountAuthenticationService {
    private final AccountRepository accountRepository;
    private final PasswordHashPort passwordHashPort;

    public AccountAuthenticationServiceImpl(
            AccountRepository accountRepository, PasswordHashPort passwordHashPort) {
        this.accountRepository = accountRepository;
        this.passwordHashPort = passwordHashPort;
    }

    @Override
    public void provision(String username, String password) {
        if (accountRepository.account(username).isEmpty()) {
            accountRepository.createAccount(username, passwordHashPort.create(password));
        }
    }

    @Override
    public long login(String username, String password) {
        var account =
                accountRepository
                        .account(username)
                        .orElseThrow(() -> new BizException(UNAUTHENTICATED));
        if (!passwordHashPort.matches(password, account.passwordHash())) {
            throw new BizException(UNAUTHENTICATED);
        }
        return account.id();
    }

    @Override
    public void requireActive(long userId) {
        if (!accountRepository.active(userId)) {
            throw new BizException(UNAUTHENTICATED);
        }
    }
}
