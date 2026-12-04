package cn.pear.ai.gateway.application.access.service.impl;

import cn.pear.ai.gateway.application.access.command.UpdateGatewayCommand;
import cn.pear.ai.gateway.application.access.dto.ApiKeyRateLimitDefaultsDTO;
import cn.pear.ai.gateway.application.access.dto.ApiKeySummaryDTO;
import cn.pear.ai.gateway.application.access.dto.CreatedApiKeyDTO;
import cn.pear.ai.gateway.application.access.dto.GatewayDTO;
import cn.pear.ai.gateway.application.access.service.AccessAppService;
import cn.pear.ai.gateway.domain.access.model.valobj.ApiKeyGrant;
import cn.pear.ai.gateway.domain.access.model.valobj.GatewayConfiguration;
import cn.pear.ai.gateway.domain.access.service.AccountAuthenticationService;
import cn.pear.ai.gateway.domain.access.service.ApiKeyAuthorizationService;
import cn.pear.ai.gateway.domain.access.service.GatewayManagementService;
import cn.pear.ai.gateway.domain.mcp.model.valobj.McpClientIdentity;
import cn.pear.ai.gateway.domain.support.model.valobj.EnableStatusEnum;
import cn.pear.ai.gateway.domain.support.model.valobj.ToolCallQuotaDefaults;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 编排管理登录、网关配置与用户凭据授权。
 *
 * @author LTWind
 * @date 2026/11/21
 */
@Service
@RequiredArgsConstructor
public class AccessAppServiceImpl implements AccessAppService {

    private final AccountAuthenticationService accountAuthenticationService;
    private final ApiKeyAuthorizationService apiKeyAuthorizationService;
    private final GatewayManagementService gatewayManagementService;
    private final ToolCallQuotaDefaults toolCallQuotaDefaults;

    /** 返回执行层和管理台共用的默认额度。 */
    @Override
    public ApiKeyRateLimitDefaultsDTO rateLimitDefaults() {
        return new ApiKeyRateLimitDefaultsDTO(toolCallQuotaDefaults.keyPerHour());
    }

    /**
     * 使用部署者提供的凭据初始化账户，保留已有账户的密码。
     *
     * @param username 管理端登录名
     * @param password 待校验或初始化的密码
     */
    @Override
    public void provision(String username, String password) {
        accountAuthenticationService.provision(username, password);
    }

    /**
     * 查找启用账户并校验密码摘要。
     *
     * @param username 管理端登录名
     * @param password 待校验或初始化的密码
     * @return 允许建立会话的用户主键
     */
    @Override
    public long login(String username, String password) {
        return accountAuthenticationService.login(username, password);
    }

    /**
     * 确认当前会话中的账户仍然启用。
     *
     * @param userId 当前用户记录主键
     */
    @Override
    public void requireActive(long userId) {
        accountAuthenticationService.requireActive(userId);
    }

    /**
     * 校验用户、凭据有效期和目标网关的有效授权。
     *
     * @param bearer 客户端提供的 Bearer 认证头
     * @param gateway 目标网关标识
     * @return 当前查询得到的凭据及目标网关身份
     */
    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public McpClientIdentity authorize(String bearer, String gateway) {
        ApiKeyGrant grant = apiKeyAuthorizationService.authorize(bearer, gateway);
        return new McpClientIdentity(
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
    @Override
    public List<GatewayDTO> gateways(long userId) {
        return gatewayManagementService.gateways(userId).stream()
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
    @Override
    @Transactional
    public String createGateway(
            long userId, String name, String description, String serverVersion, EnableStatusEnum status) {
        return gatewayManagementService.create(userId, name, description, serverVersion, status);
    }

    /** 按所有者与版本更新网关配置。 */
    @Override
    @Transactional
    public void updateGateway(long userId, UpdateGatewayCommand command) {
        GatewayConfiguration gateway =
                new GatewayConfiguration(
                        command.gatewayId(),
                        command.gatewayName(),
                        command.gatewayDesc(),
                        command.serverVersion(),
                        command.status().code(),
                        command.version());
        gatewayManagementService.update(userId, gateway);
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
    @Override
    @Transactional
    public CreatedApiKeyDTO createKey(
            long userId, String name, List<String> gateways, LocalDateTime expiry, Long rateLimitPerHour) {
        List<String> ownedGateways = gatewayManagementService.ownedScope(userId, gateways);
        var key = apiKeyAuthorizationService.issue(userId, name, ownedGateways, expiry, rateLimitPerHour);
        return new CreatedApiKeyDTO(key.keyId(), key.rawKey());
    }

    /** 设置当前用户持有的 Key 的小时额度。 */
    @Override
    @Transactional
    public void setKeyRateLimit(long userId, long keyId, Long rateLimitPerHour) {
        apiKeyAuthorizationService.setKeyRateLimit(userId, keyId, rateLimitPerHour);
    }

    /**
     * 校验整组网关归属并替换授权范围。
     *
     * @param userId 当前用户记录主键
     * @param keyId 用户凭据记录主键
     * @param gateways 选中的网关标识列表，空列表表示清空授权
     */
    @Override
    @Transactional
    public void replaceScope(long userId, long keyId, List<String> gateways) {
        apiKeyAuthorizationService.replaceScope(userId, keyId, gatewayManagementService.ownedScope(userId, gateways));
    }

    /**
     * 读取指定凭据当前的网关授权。
     *
     * @param userId 当前用户记录主键
     * @param keyId 用户凭据记录主键
     * @return 已授权的网关标识列表
     */
    @Override
    @Transactional(readOnly = true)
    public List<String> scope(long userId, long keyId) {
        return apiKeyAuthorizationService.scope(userId, keyId);
    }

    /**
     * 永久删除当前用户的凭据及其网关授权。
     *
     * @param userId 当前用户记录主键
     * @param keyId 用户凭据记录主键
     */
    @Override
    @Transactional
    public void deleteKey(long userId, long keyId) {
        apiKeyAuthorizationService.deleteKey(userId, keyId);
    }

    /**
     * 列出当前用户可展示的凭据元数据。
     *
     * @param userId 当前用户记录主键
     * @return 凭据元数据列表
     */
    @Override
    public List<ApiKeySummaryDTO> keys(long userId) {
        return apiKeyAuthorizationService.keys(userId).stream()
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

}
