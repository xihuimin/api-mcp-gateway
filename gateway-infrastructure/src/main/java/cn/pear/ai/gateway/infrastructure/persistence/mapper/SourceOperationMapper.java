package cn.pear.ai.gateway.infrastructure.persistence.mapper;

import cn.pear.ai.gateway.infrastructure.persistence.po.SourceOperationPO;

import java.util.List;

/**
 * 访问 mcp_source_operation 及相关业务查询。
 *
 * @author LTWind
 * @date 2026/11/21
 */
public interface SourceOperationMapper {
    List<SourceOperationPO> operations(long sourceId);

    List<SourceOperationPO> unpublishedOperations(long sourceId);

    void markAbsent(long sourceId);

    int insertOperation(SourceOperationPO row);

    int updateOperation(SourceOperationPO row);
}
