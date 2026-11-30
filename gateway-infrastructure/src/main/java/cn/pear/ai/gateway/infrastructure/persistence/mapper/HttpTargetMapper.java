package cn.pear.ai.gateway.infrastructure.persistence.mapper;

import cn.pear.ai.gateway.infrastructure.persistence.po.HttpTargetPO;

import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 访问 mcp_http_target 及相关业务查询。
 *
 * @author LTWind
 * @date 2026/11/21
 */
public interface HttpTargetMapper {
    List<HttpTargetPO> targets(long sourceId);

    void insertTargets(@Param("rows") List<HttpTargetPO> rows);
}
