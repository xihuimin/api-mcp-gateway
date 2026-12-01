package cn.pear.ai.gateway.infrastructure.dao.po.protocol;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * 映射数据库表 {@code mcp_api_source}。
 *
 * @author LTWind
 * @date 2026/11/21
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ApiSourcePO {
    private Long id;
    private String gatewayId;
    private String sourceCode;
    private String sourceName;
    private String sourceFormat;
    private String formatVersion;
    private byte[] sourceContent;
    private byte[] contentHash;
    private String sourceOptions;
    private Integer status;
    private Integer version;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
