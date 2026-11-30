package cn.pear.ai.gateway.infrastructure.persistence.mapper;

import cn.pear.ai.gateway.infrastructure.persistence.po.OperationTagPO;

import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 访问 mcp_operation_tag 及相关业务查询。
 *
 * @author LTWind
 * @date 2026/11/21
 */
public interface OperationTagMapper {
    void deleteTags(long operationId);

    void insertTags(@Param("rows") List<OperationTagPO> rows);
}
