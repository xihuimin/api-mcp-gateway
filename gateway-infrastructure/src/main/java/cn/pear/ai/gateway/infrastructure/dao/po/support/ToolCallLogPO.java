package cn.pear.ai.gateway.infrastructure.dao.po.support;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * 映射数据库表 {@code mcp_tool_call_log}。
 *
 * @author LTWind
 * @date 2026/11/21
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ToolCallLogPO {
    private Long id;
    private String traceId;
    private String gatewayId;
    private Long userId;
    private Long apiKeyId;
    private String sessionId;
    private Long toolId;
    private String toolName;
    private String status;
    private String errorCode;
    private String errorMessage;
    private Integer httpStatus;
    private Long costTimeMs;
    private String requestArgs;
    private String responseData;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
