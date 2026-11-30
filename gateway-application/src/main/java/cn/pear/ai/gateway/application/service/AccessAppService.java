package cn.pear.ai.gateway.application.service;

import static cn.pear.ai.gateway.domain.constant.BizErrorCodeEnum.CONFLICT;
import static cn.pear.ai.gateway.domain.constant.BizErrorCodeEnum.FORBIDDEN;
import static cn.pear.ai.gateway.domain.constant.BizErrorCodeEnum.UNAUTHENTICATED;

import cn.pear.ai.gateway.application.command.UpdateGatewayCommand;
import cn.pear.ai.gateway.application.dto.ApiKeyRateLimitDefaultsDTO;
import cn.pear.ai.gateway.application.dto.ApiKeySummaryDTO;
import cn.pear.ai.gateway.application.dto.CreatedApiKeyDTO;
import cn.pear.ai.gateway.application.dto.GatewayDTO;
import cn.pear.ai.gateway.application.dto.McpClientIdentityDTO;
import cn.pear.ai.gateway.domain.exception.BizException;
import cn.pear.ai.gateway.domain.model.access.ApiKeyFormat;
import cn.pear.ai.gateway.domain.model.access.ToolCallQuotaDefaults;
import cn.pear.ai.gateway.domain.model.gateway.EnableStatusEnum;
import cn.pear.ai.gateway.domain.model.gateway.GatewayConfiguration;
import cn.pear.ai.gateway.domain.repository.AccountRepository;
import cn.pear.ai.gateway.domain.repository.ApiKeyRepository;
import cn.pear.ai.gateway.domain.repository.GatewayRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.List;
import java.util.UUID;

/**
 * 编排管理登录、网关配置与用户凭据授权。
 *
 * @author LTWind
 * @date 2026/11/21
 */
@Service
public class AccessAppService {

    private final AccountRepository accountRepository;
    private final GatewayRepository gatewayRepository;
    private final ApiKeyRepository apiKeyRepository;
    private final SecureRandom random = new SecureRandom();
    private final ToolCallQuotaDefaults toolCallQuotaDefaults;

    public AccessAppService(
            AccountRepository accountRepository,
            GatewayRepository gatewayRepository,
            ApiKeyRepository apiKeyRepository,
            ToolCallQuotaDefaults toolCallQuotaDefaults) {
        this.accountRepository = accountRepository;
        this.gatewayRepository = gatewayRepository;
        this.apiKeyRepository = apiKeyRepository;
        this.toolCallQuotaDefaults = toolCallQuotaDefaults;
    }

    /** 返回执行层和管理台共用的默认额度。 */
    public ApiKeyRateLimitDefaultsDTO rateLimitDefaults() {
        return new ApiKeyRateLimitDefaultsDTO(toolCallQuotaDefaults.keyPerHour());
    }

    /**
     * 使用部署者提供的凭据初始化账户，保留已有账户的密码。
     *
     * @param username 管理端登录名
     * @param password 待校验或初始化的密码
     */
    public void provision(String username, String password) {
        if (accountRepository.account(username).isEmpty()) {
            accountRepository.createAccount(username, PasswordHash.create(password));
        }
    }

    /**
     * 查找启用账户并校验密码摘要。
     *
     * @param username 管理端登录名
     * @param password 待校验或初始化的密码
     * @return 允许建立会话的用户主键
     */
    public long login(String username, String password) {
        var account =
                accountRepository
                        .account(username)
                        .orElseThrow(() -> new BizException(UNAUTHENTICATED));
        if (!PasswordHash.matches(password, account.passwordHash())) {
            throw new BizException(UNAUTHENTICATED);
        }
        return account.id();
    }

    /**
     * 确认当前会话中的账户仍然启用。
     *
     * @param userId 当前用户记录主键
     */
    public void requireActive(long userId) {
        if (!accountRepository.active(userId)) {
            throw new BizException(UNAUTHENTICATED);
        }
    }

    /**
     * 确认目标网关属于登录用户。
     *
     * @param userId 当前用户记录主键
     * @param gateway 目标网关标识
     */
    public void requireOwner(long userId, String gateway) {
        if (!gatewayRepository.ownGateway(userId, gateway)) {
            throw new BizException(FORBIDDEN);
        }
    }

    /** 校验网关归属，并在调用方事务内锁定该网关。 */
    public void requireOwnerForUpdate(long userId, String gateway) {
        if (!gatewayRepository.lockOwnedGateway(userId, gateway)) {
            throw new BizException(FORBIDDEN);
        }
    }

    /**
     * 校验用户、凭据有效期和目标网关的有效授权。
     *
     * @param bearer 客户端提供的 Bearer 认证头
     * @param gateway 目标网关标识
     * @return 当前查询得到的凭据及目标网关身份
     */
    public McpClientIdentityDTO authorize(String bearer, String gateway) {
        if (bearer == null || !bearer.regionMatches(true, 0, "Bearer ", 0, 7)) {
            throw new BizException(UNAUTHENTICATED);
        }
        // 用 Key 摘要和当前 UTC 时间查库，让撤销、到期和授权变更在下一次请求时生效。
        var grant =
                apiKeyRepository
                        .authorize(
                                digest(bearer.substring(7)),
                                gateway,
                                LocalDateTime.now(ZoneOffset.UTC))
                        .orElseThrow(() -> new BizException(UNAUTHENTICATED));
        if (grant.gatewayName() == null) {
            // 查询已确认凭据有效，但未关联到可访问的目标网关。保留用户和 Key ID 供审计。
            throw new BizException(FORBIDDEN, grant.userId(), grant.keyId());
        }
        return new McpClientIdentityDTO(
                grant.userId(),
                grant.keyId(),
                gateway,
                grant.gatewayName(),
                grant.gatewayDesc(),
                grant.serverVersion(),
                grant.rateLimitPerHour());
    }

    /**
     * 按用户列出拥有的网关及配置版本。
     *
     * @param userId 当前用户记录主键
     * @return 属于该用户的网关列表
     */
    public List<GatewayDTO> gateways(long userId) {
        return gatewayRepository.gateways(userId).stream()
                .map(
                        gateway ->
                                new GatewayDTO(
                                        gateway.gatewayId(),
                                        gateway.gatewayName(),
                                        gateway.gatewayDesc(),
                                        gateway.serverVersion(),
                                        gateway.status(),
                                        gateway.version()))
                .toList();
    }

    /** 创建网关并返回系统分配的标识。 */
    @Transactional
    public String createGateway(
            long userId, String name, String description, String serverVersion, EnableStatusEnum status) {
        String gatewayId = UUID.randomUUID().toString();
        gatewayRepository.createGateway(
                userId, new GatewayConfiguration(gatewayId, name, description, serverVersion, status.code(), 1));
        return gatewayId;
    }

    /** 按所有者与版本更新网关配置。 */
    @Transactional
    public void updateGateway(long userId, UpdateGatewayCommand command) {
        requireOwner(userId, command.gatewayId());
        GatewayConfiguration gateway =
                new GatewayConfiguration(
                        command.gatewayId(),
                        command.gatewayName(),
                        command.gatewayDesc(),
                        command.serverVersion(),
                        command.status().code(),
                        command.version());
        if (!gatewayRepository.updateGateway(userId, gateway)) {
            throw new BizException(CONFLICT);
        }
    }

    /**
     * 新建用户凭据并在同一事务保存初始网关授权。
     *
     * @param userId 当前用户记录主键
     * @param name 用户设置的凭据名称
     * @param gateways 选中的网关标识列表，空列表表示清空授权
     * @param expiry 可空的 UTC 过期时间
     * @param rateLimitPerHour 自定义小时额度，空值使用部署默认额度
     * @return 新建凭据的标识和仅在创建时返回的明文
     */
    @Transactional
    public CreatedApiKeyDTO createKey(
            long userId, String name, List<String> gateways, LocalDateTime expiry, Long rateLimitPerHour) {
        List<String> ownedGateways = ownedScope(userId, gateways);
        byte[] randomBytes = new byte[ApiKeyFormat.RANDOM_BYTES];
        random.nextBytes(randomBytes);
        String apiKey = ApiKeyFormat.PREFIX + Base64.getUrlEncoder().withoutPadding().encodeToString(randomBytes);
        long keyId =
                apiKeyRepository.createKey(
                        userId, name, digest(apiKey), apiKey.substring(0, 12), expiry, ownedGateways, rateLimitPerHour);
        return new CreatedApiKeyDTO(keyId, apiKey);
    }

    /** 设置当前用户持有的 Key 的小时额度。 */
    @Transactional
    public void setKeyRateLimit(long userId, long keyId, Long rateLimitPerHour) {
        if (!apiKeyRepository.setRateLimit(userId, keyId, rateLimitPerHour)) {
            throw new BizException(FORBIDDEN);
        }
    }

    private List<String> ownedScope(long userId, List<String> gateways) {
        List<String> selected = gateways.stream().distinct().sorted().toList();
        if (!selected.isEmpty()
                && gatewayRepository.ownedCount(userId, selected) != selected.size()) {
            throw new BizException(FORBIDDEN);
        }
        return selected;
    }

    /**
     * 校验整组网关归属并替换授权范围。
     *
     * @param userId 当前用户记录主键
     * @param keyId 用户凭据记录主键
     * @param gateways 选中的网关标识列表，空列表表示清空授权
     */
    @Transactional
    public void replaceScope(long userId, long keyId, List<String> gateways) {
        if (!apiKeyRepository.replaceScope(userId, keyId, ownedScope(userId, gateways))) {
            throw new BizException(FORBIDDEN);
        }
    }

    /**
     * 读取指定凭据当前的网关授权。
     *
     * @param userId 当前用户记录主键
     * @param keyId 用户凭据记录主键
     * @return 已授权的网关标识列表
     */
    @Transactional(readOnly = true)
    public List<String> scope(long userId, long keyId) {
        return apiKeyRepository
                .scope(userId, keyId)
                .orElseThrow(() -> new BizException(FORBIDDEN));
    }

    /**
     * 撤销当前用户的指定凭据。
     *
     * @param userId 当前用户记录主键
     * @param keyId 用户凭据记录主键
     */
    @Transactional
    public void revoke(long userId, long keyId) {
        if (!apiKeyRepository.revoke(userId, keyId)) {
            throw new BizException(FORBIDDEN);
        }
    }

    /**
     * 列出当前用户可展示的凭据元数据。
     *
     * @param userId 当前用户记录主键
     * @return 凭据元数据列表
     */
    public List<ApiKeySummaryDTO> keys(long userId) {
        return apiKeyRepository.keys(userId).stream()
                .map(
                        key ->
                                new ApiKeySummaryDTO(
                                        key.id(),
                                        key.keyName(),
                                        key.keyPrefix(),
                                        key.expireTime(),
                                        key.status(),
                                        key.rateLimitPerHour(),
                                        toolCallQuotaDefaults.limitFor(key.rateLimitPerHour())))
                .toList();
    }

    private static byte[] digest(String raw) {
        try {
            return MessageDigest.getInstance("SHA-256")
                    .digest(raw.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException failure) {
            throw new IllegalStateException(failure);
        }
    }
}
