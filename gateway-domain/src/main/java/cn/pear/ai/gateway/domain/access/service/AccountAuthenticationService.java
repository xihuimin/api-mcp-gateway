package cn.pear.ai.gateway.domain.access.service;

import static cn.pear.ai.gateway.domain.support.constant.BizErrorCodeEnum.UNAUTHENTICATED;

import cn.pear.ai.gateway.domain.access.adapter.port.PasswordHashPort;
import cn.pear.ai.gateway.domain.access.adapter.repository.AccountRepository;
import cn.pear.ai.gateway.domain.support.exception.BizException;

public class AccountAuthenticationService {
    private final AccountRepository accountRepository;
    private final PasswordHashPort passwordHashPort;

    public AccountAuthenticationService(
            AccountRepository accountRepository, PasswordHashPort passwordHashPort) {
        this.accountRepository = accountRepository;
        this.passwordHashPort = passwordHashPort;
    }

    public void provision(String username, String password) {
        if (accountRepository.account(username).isEmpty()) {
            accountRepository.createAccount(username, passwordHashPort.create(password));
        }
    }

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

    public void requireActive(long userId) {
        if (!accountRepository.active(userId)) {
            throw new BizException(UNAUTHENTICATED);
        }
    }
}
