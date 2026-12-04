package cn.pear.ai.gateway.interfaces.web.controller;

import cn.pear.ai.gateway.application.access.dto.ApiKeyRateLimitDefaultsDTO;
import cn.pear.ai.gateway.application.access.dto.ApiKeySummaryDTO;
import cn.pear.ai.gateway.application.access.dto.CreatedApiKeyDTO;
import cn.pear.ai.gateway.application.access.service.AccessAppService;
import cn.pear.ai.gateway.domain.support.exception.BizException;
import cn.pear.ai.gateway.interfaces.web.filter.AdminSession;
import cn.pear.ai.gateway.interfaces.web.request.CreateApiKeyRequest;
import cn.pear.ai.gateway.interfaces.web.request.UpdateApiKeyRateLimitRequest;
import cn.pear.ai.gateway.interfaces.web.request.UpdateApiKeyScopeRequest;
import cn.pear.ai.gateway.interfaces.web.response.ApiResponse;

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
 * 管理当前用户的 API Key、网关授权和调用额度。
 *
 * @author LTWind
 * @date 2026/12/04
 */
@RestController
@RequestMapping("/admin")
@Slf4j
public class ApiKeyController {
    private final AccessAppService accessAppService;

    public ApiKeyController(AccessAppService accessAppService) {
        this.accessAppService = accessAppService;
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
     * 永久删除当前用户的 API Key 及其全部网关授权，保留历史调用日志。
     *
     * @param adminUserId 当前会话关联的用户主键
     * @param id 要删除的 API Key 标识
     * @return 删除成功响应，数据字段为空
     * @throws BizException 凭据不属于当前用户或不可访问时抛出
     */
    @DeleteMapping("/keys/{id}")
    public ApiResponse<Void> deleteKey(@RequestAttribute(AdminSession.USER_ID_ATTRIBUTE) long adminUserId, @PathVariable long id) {
        accessAppService.deleteKey(adminUserId, id);
        log.info("API key deleted: userId={}, keyId={}", adminUserId, id);
        return ApiResponse.ok(null);
    }

    private static Long rateLimitValue(BigDecimal value) {
        return value == null ? null : value.longValueExact();
    }
}
