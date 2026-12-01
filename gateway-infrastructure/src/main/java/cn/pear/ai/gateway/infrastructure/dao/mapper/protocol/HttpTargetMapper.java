package cn.pear.ai.gateway.infrastructure.dao.mapper.protocol;

import cn.pear.ai.gateway.infrastructure.dao.po.protocol.HttpTargetPO;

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
