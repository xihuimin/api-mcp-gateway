package cn.pear.ai.gateway.interfaces.web.controller;

import cn.pear.ai.gateway.application.protocol.command.ImportOpenApiCommand;
import cn.pear.ai.gateway.application.protocol.command.ImportOpenApiUrlCommand;
import cn.pear.ai.gateway.application.protocol.service.OpenApiImportAppService;
import cn.pear.ai.gateway.domain.support.exception.BizException;
import cn.pear.ai.gateway.interfaces.web.filter.AdminSession;
import cn.pear.ai.gateway.interfaces.web.request.OpenApiUrlImportRequest;
import cn.pear.ai.gateway.interfaces.web.response.ApiResponse;

import jakarta.validation.Valid;

import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 接收指定网关与来源的规范原文。
 *
 * @author LTWind
 * @date 2026/11/20
 */
@RestController
public class OpenApiImportController {
    private final OpenApiImportAppService openApiImportAppService;

    public OpenApiImportController(OpenApiImportAppService openApiImportAppService) {
        this.openApiImportAppService = openApiImportAppService;
    }

    /**
     * 解析提交的 JSON 或 YAML 规范，并将操作原子发布到指定来源。
     *
     * @param adminUserId 当前会话关联的用户主键
     * @param gateway 目标网关标识
     * @param code 此网关内的来源编码，使用相同编码可重新导入
     * @param name 可选的来源名称，省略时使用来源编码
     * @param baseUrl 可选的下游基础地址覆盖值
     * @param specification 待导入的 OpenAPI 原文
     * @return 成功响应，{@code data.toolCount} 为本次发布的工具数
     * @throws IllegalArgumentException 来源编码或名称无效时抛出
     * @throws BizException 当前用户不拥有目标网关、OpenAPI 规范无效或发布标识冲突时抛出
     */
    @PostMapping(
            value = "/admin/gateways/{gateway}/sources/{code}/import",
            consumes = {"application/json", "application/yaml", "application/x-yaml"})
    public ApiResponse<Map<String, Integer>> publish(
            @RequestAttribute(AdminSession.USER_ID_ATTRIBUTE) long adminUserId,
            @PathVariable String gateway,
            @PathVariable String code,
            @RequestParam(required = false) String name,
            @RequestParam(required = false) String baseUrl,
            @RequestBody byte[] specification) {
        int count =
                openApiImportAppService.importOpenApi(
                        new ImportOpenApiCommand(
                                adminUserId,
                                gateway,
                                code,
                                sourceName(code, name),
                                specification,
                                baseUrl));
        return ApiResponse.ok(Map.of("toolCount", count));
    }

    /**
     * 确认目标网关归属后，从指定地址获取 OpenAPI 规范并发布。
     *
     * @param adminUserId 当前会话关联的用户主键
     * @param gateway 目标网关标识
     * @param code 此网关内的来源编码，使用相同编码可重新导入
     * @param name 可选的来源名称，省略时使用来源编码
     * @param baseUrl 可选的下游基础地址覆盖值
     * @param request 包含远程规范下载地址的请求
     * @return 成功响应，{@code data.toolCount} 为本次发布的工具数
     * @throws IllegalArgumentException 来源编码或名称无效时抛出
     * @throws BizException 当前用户不拥有目标网关、规范无法获取、内容无效或发布标识冲突时抛出
     */
    @PostMapping(
            value = "/admin/gateways/{gateway}/sources/{code}/import-url",
            consumes = "application/json")
    public ApiResponse<Map<String, Integer>> publishFromUrl(
            @RequestAttribute(AdminSession.USER_ID_ATTRIBUTE) long adminUserId,
            @PathVariable String gateway,
            @PathVariable String code,
            @RequestParam(required = false) String name,
            @RequestParam(required = false) String baseUrl,
            @Valid @RequestBody OpenApiUrlImportRequest request) {
        int count =
                openApiImportAppService.importOpenApiFromUrl(
                        new ImportOpenApiUrlCommand(
                                adminUserId, gateway, code, sourceName(code, name), request.url(), baseUrl));
        return ApiResponse.ok(Map.of("toolCount", count));
    }

    private static String sourceName(String code, String name) {
        if (!code.matches("[A-Za-z0-9_-]{1,64}")
                || (name != null && (name.isBlank() || name.length() > 128))) {
            throw new IllegalArgumentException("Invalid source");
        }
        return name == null ? code : name;
    }
}
