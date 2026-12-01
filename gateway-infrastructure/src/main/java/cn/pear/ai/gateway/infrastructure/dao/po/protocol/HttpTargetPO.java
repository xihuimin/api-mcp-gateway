package cn.pear.ai.gateway.infrastructure.dao.po.protocol;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * 映射数据库表 {@code mcp_http_target}。
 *
 * @author LTWind
 * @date 2026/11/21
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class HttpTargetPO {
    private Long id;
    private Long sourceId;
    private String baseUrl;
    private String defaultOptions;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
