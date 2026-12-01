package cn.pear.ai.gateway.infrastructure.dao.po.protocol;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * 映射数据库表 {@code mcp_source_operation}。
 *
 * @author LTWind
 * @date 2026/11/21
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SourceOperationPO {
    private Long id;
    private Long operationId;
    private Long sourceId;
    private Long targetId;
    private String httpMethod;
    private String pathTemplate;
    private Integer presentInSource;
    private String callOptions;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
