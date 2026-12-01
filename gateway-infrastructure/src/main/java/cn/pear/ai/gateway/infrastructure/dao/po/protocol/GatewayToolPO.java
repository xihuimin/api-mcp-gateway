package cn.pear.ai.gateway.infrastructure.dao.po.protocol;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * 映射数据库表 {@code mcp_gateway_tool}。
 *
 * @author LTWind
 * @date 2026/11/21
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class GatewayToolPO {
    private Long id;
    private String gatewayId;
    private Long toolId;
    private Long operationId;
    private String toolName;
    private String toolDescription;
    private String inputSchema;
    private Integer toolVersion;
    private Integer status;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
