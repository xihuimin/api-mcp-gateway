package cn.pear.ai.gateway.interfaces.web.controller;

import cn.pear.ai.gateway.application.access.command.UpdateGatewayCommand;
import cn.pear.ai.gateway.application.access.dto.ApiKeyRateLimitDefaultsDTO;
import cn.pear.ai.gateway.application.access.dto.ApiKeySummaryDTO;
import cn.pear.ai.gateway.application.access.dto.CreatedApiKeyDTO;
import cn.pear.ai.gateway.application.access.dto.GatewayDTO;
import cn.pear.ai.gateway.application.protocol.dto.SourceSummaryDTO;
import cn.pear.ai.gateway.application.protocol.dto.ToolDetailDTO;
import cn.pear.ai.gateway.application.protocol.dto.ToolSummaryDTO;
import cn.pear.ai.gateway.application.access.service.AccessAppService;
import cn.pear.ai.gateway.application.protocol.service.ToolManagementAppService;
import cn.pear.ai.gateway.domain.support.exception.BizException;
import cn.pear.ai.gateway.domain.support.model.valobj.EnableStatusEnum;
import cn.pear.ai.gateway.interfaces.web.filter.AdminSession;
import cn.pear.ai.gateway.interfaces.web.request.AdminLoginRequest;
import cn.pear.ai.gateway.interfaces.web.request.CreateApiKeyRequest;
import cn.pear.ai.gateway.interfaces.web.request.CreateGatewayRequest;
import cn.pear.ai.gateway.interfaces.web.request.UpdateApiKeyRateLimitRequest;
import cn.pear.ai.gateway.interfaces.web.request.UpdateApiKeyScopeRequest;
import cn.pear.ai.gateway.interfaces.web.request.UpdateGatewayRequest;
import cn.pear.ai.gateway.interfaces.web.request.UpdatePublicationStatusRequest;
import cn.pear.ai.gateway.interfaces.web.response.ApiResponse;
import cn.pear.ai.gateway.interfaces.web.response.CreateGatewayResponse;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;

import lombok.extern.slf4j.Slf4j;

import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;

/**
 * 管理用户登录、网关配置、凭据范围及发布状态。
 *
 * @author LTWind
 * @date 2026/11/21
 */
@RestController
@RequestMapping("/admin")
@Slf4j
public class AdminController {
    private final AccessAppService accessAppService;
    private final ToolManagementAppService toolManagementAppService;

    public AdminController(AccessAppService accessAppService, ToolManagementAppService toolManagementAppService) {
        this.accessAppService = accessAppService;
        this.toolManagementAppService = toolManagementAppService;
    }

    /**
     * 校验管理账号凭据并建立新会话，替换当前请求已有的会话。
     *
     * @param form 管理账号的登录名和密码
     * @param request 用于建立 HTTP 会话的当前请求
     * @return 登录成功响应，数据字段为空
     * @throws BizException 账户不可用或凭据校验失败时抛出
     */
    @PostMapping(value = "/login", consumes = "application/json")
    public ApiResponse<Void> login(@Valid @RequestBody AdminLoginRequest form, HttpServletRequest request) {
        long userId = accessAppService.login(form.username(), form.password());
        AdminSession.login(request, userId);
        log.info("Admin session established: userId={}", userId);
        return ApiResponse.ok(null);
    }

    /**
     * 使管理端的当前 HTTP 会话失效。
     *
     * @param request 携带当前会话的 HTTP 请求
     * @return 退出成功响应，数据字段为空
     */
    @PostMapping(value = "/logout", consumes = "application/json")
    public ApiResponse<Void> logout(HttpServletRequest request) {
        AdminSession.logout(request);
        return ApiResponse.ok(null);
    }

    /**
     * 列出当前管理用户拥有的网关。
     *
     * @param adminUserId 当前会话关联的用户主键
     * @return 网关配置列表，含更新时用于并发校验的版本号
     */
    @GetMapping("/gateways")
    public ApiResponse<List<GatewayDTO>> gateways(@RequestAttribute(AdminSession.USER_ID_ATTRIBUTE) long adminUserId) {
        return ApiResponse.ok(accessAppService.gateways(adminUserId));
    }

    /**
     * 为当前管理用户创建网关，标识由系统分配。
     *
     * @param adminUserId 当前会话关联的用户主键
     * @param config 网关名称、描述、服务版本及初始启用状态
     * @return 新网关的标识
     */
    @PostMapping(value = "/gateways", consumes = "application/json")
    public ApiResponse<CreateGatewayResponse> create(
            @RequestAttribute(AdminSession.USER_ID_ATTRIBUTE) long adminUserId,
            @Valid @RequestBody CreateGatewayRequest config) {
        String gatewayId =
                accessAppService.createGateway(
                        adminUserId,
                        config.gatewayName(),
                        config.gatewayDesc(),
                        config.serverVersion(),
                        EnableStatusEnum.fromCode(config.status()));
        return ApiResponse.ok(new CreateGatewayResponse(gatewayId));
    }

    /**
     * 按调用方提交的配置版本更新网关，避免覆盖并发修改。
     *
     * @param adminUserId 当前会话关联的用户主键
     * @param gateway 路径中指定的目标网关标识
     * @param config 完整的网关配置和调用方读取时获得的版本
     * @return 更新成功响应，数据字段为空
     * @throws IllegalArgumentException 路径标识与请求体中的网关标识不一致时抛出
     * @throws BizException 当前用户不拥有网关或配置版本发生冲突时抛出
     */
    @PutMapping(value = "/gateways/{gateway}", consumes = "application/json")
    public ApiResponse<Void> update(
            @RequestAttribute(AdminSession.USER_ID_ATTRIBUTE) long adminUserId,
            @PathVariable String gateway,
            @Valid @RequestBody UpdateGatewayRequest config) {
        if (!gateway.equals(config.gatewayId())) {
            throw new IllegalArgumentException("Gateway mismatch");
        }
        UpdateGatewayCommand command = new UpdateGatewayCommand(
                config.gatewayId(),
                config.gatewayName(),
                config.gatewayDesc(),
                config.serverVersion(),
                EnableStatusEnum.fromCode(config.status()),
                config.version());
        accessAppService.updateGateway(adminUserId, command);
        return ApiResponse.ok(null);
    }

    /**
     * 创建 API Key 并保存初始网关授权。明文凭据仅在创建时返回。
     *
     * @param adminUserId 当前会话关联的用户主键
     * @param request 凭据名称、可选过期时间、初始授权范围和小时额度
     * @param response 当前 HTTP 响应，用于标记凭据响应禁止缓存
     * @return 新凭据的标识和明文
     * @throws BizException 请求为当前用户不拥有的网关授权时抛出
     */
    @PostMapping(value = "/keys", consumes = "application/json")
    public ApiResponse<CreatedApiKeyDTO> createKey(
            @RequestAttribute(AdminSession.USER_ID_ATTRIBUTE) long adminUserId,
            @Valid @RequestBody CreateApiKeyRequest request,
            HttpServletResponse response) {
        response.setHeader("Cache-Control", "no-store");
        var expiry =
                request.expireTime() == null
                        ? null
                        : LocalDateTime.ofInstant(request.expireTime(), ZoneOffset.UTC);
        var createdKey = accessAppService.createKey(adminUserId, request.name(), request.gateways(), expiry,
                rateLimitValue(request.rateLimitPerHour()));
        log.info("API key created: userId={}, keyId={}", adminUserId, createdKey.id());
        return ApiResponse.ok(createdKey);
    }

    /**
     * 查询当前用户的 API Key 元数据。
     *
     * @param adminUserId 当前会话关联的用户主键
     * @return 凭据展示信息，含用户设置的额度及实际生效的额度
     */
    @GetMapping("/keys")
    public ApiResponse<List<ApiKeySummaryDTO>> keys(
            @RequestAttribute(AdminSession.USER_ID_ATTRIBUTE) long adminUserId) {
        return ApiResponse.ok(accessAppService.keys(adminUserId));
    }

    /**
     * 查询部署默认的 API Key 小时额度。
     *
     * @return 未设置自定义额度的 API Key 使用的每小时调用上限
     */
    @GetMapping("/rate-limits/defaults")
    public ApiResponse<ApiKeyRateLimitDefaultsDTO> rateLimitDefaults() {
        return ApiResponse.ok(accessAppService.rateLimitDefaults());
    }

    /**
     * 更新 API Key 的小时额度。显式传入空值时恢复部署默认额度。
     *
     * @param adminUserId 当前会话关联的用户主键
     * @param id API Key 的数字标识
     * @param form 新的小时额度，零表示禁用工具调用
     * @return 更新成功响应，数据字段为空
     * @throws BizException 凭据不属于当前用户或不可访问时抛出
     */
    @PutMapping(value = "/keys/{id}/rate-limit", consumes = "application/json")
    public ApiResponse<Void> keyRateLimit(
            @RequestAttribute(AdminSession.USER_ID_ATTRIBUTE) long adminUserId,
            @PathVariable long id,
            @Valid @RequestBody UpdateApiKeyRateLimitRequest form) {
        accessAppService.setKeyRateLimit(adminUserId, id, rateLimitValue(form.rateLimitPerHour()));
        return ApiResponse.ok(null);
    }

    /**
     * 整体替换 API Key 的授权范围。提交空列表可清空授权。
     *
     * @param adminUserId 当前会话关联的用户主键
     * @param id API Key 的数字标识
     * @param scope 替换后的完整网关授权范围
     * @return 更新成功响应，数据字段为空
     * @throws BizException 当前用户对该凭据或任一目标网关无权操作时抛出
     */
    @PutMapping(value = "/keys/{id}/gateways", consumes = "application/json")
    public ApiResponse<Void> scope(
            @RequestAttribute(AdminSession.USER_ID_ATTRIBUTE) long adminUserId,
            @PathVariable long id,
            @Valid @RequestBody UpdateApiKeyScopeRequest scope) {
        accessAppService.replaceScope(adminUserId, id, scope.gateways());
        log.info("API key gateway grants updated: userId={}, keyId={}", adminUserId, id);
        return ApiResponse.ok(null);
    }

    /**
     * 查询当前用户持有的 API Key 的网关授权。
     *
     * @param adminUserId 当前会话关联的用户主键
     * @param id API Key 的数字标识
     * @return 已授权的网关标识，授权范围为空时返回空列表
     * @throws BizException 凭据不属于当前用户或不可访问时抛出
     */
    @GetMapping("/keys/{id}/gateways")
    public ApiResponse<List<String>> scope(@RequestAttribute(AdminSession.USER_ID_ATTRIBUTE) long adminUserId, @PathVariable long id) {
        return ApiResponse.ok(accessAppService.scope(adminUserId, id));
    }

    /**
     * 列出指定网关中已登记的 OpenAPI 来源。
     *
     * @param adminUserId 当前会话关联的用户主键
     * @param gateway 目标网关标识
     * @return 来源列表，含各来源的状态、版本和工具数量
     * @throws BizException 当前用户不拥有目标网关时抛出
     */
    @GetMapping("/gateways/{gateway}/sources")
    public ApiResponse<List<SourceSummaryDTO>> sources(
            @RequestAttribute(AdminSession.USER_ID_ATTRIBUTE) long adminUserId, @PathVariable String gateway) {
        return ApiResponse.ok(toolManagementAppService.sources(adminUserId, gateway));
    }

    /**
     * 查询管理端的工具清单，包含已禁用的工具和已从来源移除的操作。
     *
     * @param adminUserId 当前会话关联的用户主键
     * @param gateway 目标网关标识
     * @return 工具标识、来源、启用状态及操作是否仍存在于当前规范
     * @throws BizException 当前用户不拥有目标网关时抛出
     */
    @GetMapping("/gateways/{gateway}/tools")
    public ApiResponse<List<ToolSummaryDTO>> tools(
            @RequestAttribute(AdminSession.USER_ID_ATTRIBUTE) long adminUserId, @PathVariable String gateway) {
        return ApiResponse.ok(toolManagementAppService.tools(adminUserId, gateway));
    }

    /**
     * 查询工具的已发布定义及其在当前 OpenAPI 规范中的对应操作。
     *
     * @param adminUserId 当前会话关联的用户主键
     * @param gateway 目标网关标识
     * @param id 工具的数字标识
     * @return 工具详情，当前规范已移除对应操作时仍返回已发布的输入 Schema
     * @throws BizException 当前用户不拥有目标网关或工具不存在时抛出
     */
    @GetMapping("/gateways/{gateway}/tools/{id}")
    public ApiResponse<ToolDetailDTO> toolDetail(
            @RequestAttribute(AdminSession.USER_ID_ATTRIBUTE) long adminUserId, @PathVariable String gateway, @PathVariable long id) {
        return ApiResponse.ok(toolManagementAppService.toolDetail(adminUserId, gateway, id));
    }

    /**
     * 删除工具的发布记录，保留来源定义和历史调用记录。
     *
     * @param adminUserId 当前会话关联的用户主键
     * @param gateway 目标网关标识
     * @param id 要删除的工具标识
     * @return 删除成功响应，数据字段为空
     * @throws BizException 当前用户不拥有目标网关或工具不存在时抛出
     */
    @DeleteMapping("/gateways/{gateway}/tools/{id}")
    public ApiResponse<Void> deleteTool(
            @RequestAttribute(AdminSession.USER_ID_ATTRIBUTE) long adminUserId, @PathVariable String gateway, @PathVariable long id) {
        toolManagementAppService.deleteTool(adminUserId, gateway, id);
        return ApiResponse.ok(null);
    }

    /**
     * 撤销 API Key。后续 MCP 请求将按撤销后的状态鉴权。
     *
     * @param adminUserId 当前会话关联的用户主键
     * @param id 要撤销的 API Key 标识
     * @return 撤销成功响应，数据字段为空
     * @throws BizException 凭据不属于当前用户或不可访问时抛出
     */
    @DeleteMapping("/keys/{id}")
    public ApiResponse<Void> revoke(@RequestAttribute(AdminSession.USER_ID_ATTRIBUTE) long adminUserId, @PathVariable long id) {
        accessAppService.revoke(adminUserId, id);
        log.info("API key revoked: userId={}, keyId={}", adminUserId, id);
        return ApiResponse.ok(null);
    }

    /**
     * 控制单个已发布工具在目标网关中的启用状态。
     *
     * @param adminUserId 当前会话关联的用户主键
     * @param gateway 目标网关标识
     * @param id 工具的数字标识
     * @param form 新状态，零表示禁用，一表示启用
     * @return 更新成功响应，数据字段为空
     * @throws BizException 当前用户对目标网关或工具无权操作时抛出
     */
    @PutMapping(value = "/gateways/{gateway}/tools/{id}/status", consumes = "application/json")
    public ApiResponse<Void> toolStatus(
            @RequestAttribute(AdminSession.USER_ID_ATTRIBUTE) long adminUserId,
            @PathVariable String gateway,
            @PathVariable long id,
            @Valid @RequestBody UpdatePublicationStatusRequest form) {
        toolManagementAppService.setToolStatus(adminUserId, gateway, id, EnableStatusEnum.fromCode(form.status()));
        return ApiResponse.ok(null);
    }

    /**
     * 更新来源的启用状态，控制该来源的工具在网关中的可用性。
     *
     * @param adminUserId 当前会话关联的用户主键
     * @param gateway 目标网关标识
     * @param code 此网关内的来源编码
     * @param form 新状态，零表示禁用，一表示启用
     * @return 更新成功响应，数据字段为空
     * @throws BizException 当前用户对目标网关或来源无权操作时抛出
     */
    @PutMapping(value = "/gateways/{gateway}/sources/{code}/status", consumes = "application/json")
    public ApiResponse<Void> sourceStatus(
            @RequestAttribute(AdminSession.USER_ID_ATTRIBUTE) long adminUserId,
            @PathVariable String gateway,
            @PathVariable String code,
            @Valid @RequestBody UpdatePublicationStatusRequest form) {
        toolManagementAppService.setSourceStatus(adminUserId, gateway, code, EnableStatusEnum.fromCode(form.status()));
        return ApiResponse.ok(null);
    }

    private static Long rateLimitValue(BigDecimal value) {
        return value == null ? null : value.longValueExact();
    }
}
