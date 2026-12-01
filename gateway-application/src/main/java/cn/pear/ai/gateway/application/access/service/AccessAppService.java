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

public interface AccessAppService {
    ApiKeyRateLimitDefaultsDTO rateLimitDefaults();

    void provision(String username, String password);

    long login(String username, String password);

    void requireActive(long userId);

    void requireOwner(long userId, String gateway);

    void requireOwnerForUpdate(long userId, String gateway);

    McpClientIdentity authorize(String bearer, String gateway);

    List<GatewayDTO> gateways(long userId);

    String createGateway(
            long userId, String name, String description, String serverVersion, EnableStatusEnum status);

    void updateGateway(long userId, UpdateGatewayCommand command);

    CreatedApiKeyDTO createKey(
            long userId, String name, List<String> gateways, LocalDateTime expiry, Long rateLimitPerHour);

    void setKeyRateLimit(long userId, long keyId, Long rateLimitPerHour);

    void replaceScope(long userId, long keyId, List<String> gateways);

    List<String> scope(long userId, long keyId);

    void revoke(long userId, long keyId);

    List<ApiKeySummaryDTO> keys(long userId);
}
