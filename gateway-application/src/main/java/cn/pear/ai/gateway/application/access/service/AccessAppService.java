package cn.pear.ai.gateway.application.access.service;

import cn.pear.ai.gateway.application.access.command.UpdateGatewayCommand;
import cn.pear.ai.gateway.application.access.dto.ApiKeyRateLimitDefaultsDTO;
import cn.pear.ai.gateway.application.access.dto.ApiKeySummaryDTO;
import cn.pear.ai.gateway.application.access.dto.CreatedApiKeyDTO;
import cn.pear.ai.gateway.application.access.dto.GatewayDTO;
import cn.pear.ai.gateway.domain.mcp.model.valobj.McpClientIdentity;
import cn.pear.ai.gateway.domain.support.model.valobj.EnableStatusEnum;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 管理账户、网关配置与客户端授权的用例入口。
 *
 * @author LTWind
 * @date 2026/12/01
 */
public interface AccessAppService {
    /**
     * 读取执行与管理页面共用的默认额度。
     *
     * @return 默认的每小时调用额度
     */
    ApiKeyRateLimitDefaultsDTO rateLimitDefaults();

    /**
     * 使用部署者提供的凭据初始化账户，保留已有账户的密码。
     *
     * @param username 管理端登录名
     * @param password 待校验或初始化的密码
     */
    void provision(String username, String password);

    /**
     * 查找启用账户并校验密码摘要。
     *
     * @param username 管理端登录名
     * @param password 待校验或初始化的密码
     * @return 允许建立会话的用户主键
     */
    long login(String username, String password);

    /**
     * 确认当前会话中的账户仍然启用。
     *
     * @param userId 当前用户记录主键
     */
    void requireActive(long userId);

    /**
     * 校验用户、凭据有效期和目标网关的有效授权。
     *
     * @param bearer 客户端提供的 Bearer 认证头
     * @param gateway 目标网关标识
     * @return 当前查询得到的凭据及目标网关身份
     */
    McpClientIdentity authorize(String bearer, String gateway);

    /**
     * 按用户列出拥有的网关及配置版本。
     *
     * @param userId 当前用户记录主键
     * @return 属于该用户的网关列表
     */
    List<GatewayDTO> gateways(long userId);

    /**
     * 创建网关并分配新标识。
     *
     * @param userId 网关所有者
     * @param name 网关名称
     * @param description 网关说明
     * @param serverVersion 公告的 MCP 服务版本
     * @param status 初始启停状态
     * @return 新网关标识
     */
    String createGateway(
            long userId, String name, String description, String serverVersion, EnableStatusEnum status);

    /**
     * 按所有者和预期版本更新网关配置。
     *
     * @param userId 当前管理用户主键
     * @param command 含预期版本的网关配置
     */
    void updateGateway(long userId, UpdateGatewayCommand command);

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
    CreatedApiKeyDTO createKey(
            long userId, String name, List<String> gateways, LocalDateTime expiry, Long rateLimitPerHour);

    /**
     * 设置用户持有的 Key 的每小时额度。
     *
     * @param userId 当前管理用户主键
     * @param keyId 凭据主键
     * @param rateLimitPerHour 自定义额度，为空时使用默认值
     */
    void setKeyRateLimit(long userId, long keyId, Long rateLimitPerHour);

    /**
     * 校验整组网关归属并替换授权范围。
     *
     * @param userId 当前用户记录主键
     * @param keyId 用户凭据记录主键
     * @param gateways 选中的网关标识列表，空列表表示清空授权
     */
    void replaceScope(long userId, long keyId, List<String> gateways);

    /**
     * 读取指定凭据当前的网关授权。
     *
     * @param userId 当前用户记录主键
     * @param keyId 用户凭据记录主键
     * @return 已授权的网关标识列表
     */
    List<String> scope(long userId, long keyId);

    /**
     * 永久删除当前用户的凭据及其网关授权。
     *
     * @param userId 当前用户记录主键
     * @param keyId 用户凭据记录主键
     */
    void deleteKey(long userId, long keyId);

    /**
     * 列出当前用户可展示的凭据元数据。
     *
     * @param userId 当前用户记录主键
     * @return 凭据元数据列表
     */
    List<ApiKeySummaryDTO> keys(long userId);
}
