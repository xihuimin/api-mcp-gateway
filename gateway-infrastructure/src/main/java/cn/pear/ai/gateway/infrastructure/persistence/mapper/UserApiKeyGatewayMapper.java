package cn.pear.ai.gateway.infrastructure.persistence.mapper;

import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 访问 mcp_user_api_key_gateway 及相关业务查询。
 *
 * @author LTWind
 * @date 2026/11/21
 */
public interface UserApiKeyGatewayMapper {
    void clearScope(long keyId);

    void addScope(@Param("keyId") long keyId, @Param("gateways") List<String> gateways);

    List<String> scope(long keyId);
}
