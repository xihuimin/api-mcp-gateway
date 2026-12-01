package cn.pear.ai.gateway.infrastructure.dao.po.protocol;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * 映射数据库表 {@code mcp_request_binding}。
 *
 * @author LTWind
 * @date 2026/11/21
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RequestBindingPO {
    private Long id;
    private Long operationId;
    private String argumentPath;
    private String location;
    private String destination;
    private String serialization;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
