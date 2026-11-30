package cn.pear.ai.gateway.infrastructure.persistence.po;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * 映射数据库表 {@code mcp_user_api_key}。
 *
 * @author LTWind
 * @date 2026/11/21
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserApiKeyPO {
    private Long id;
    private Long userId;
    private String keyName;
    private byte[] keyHash;
    private String keyPrefix;
    private LocalDateTime expireTime;
    private Integer status;
    private Long rateLimitPerHour;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
