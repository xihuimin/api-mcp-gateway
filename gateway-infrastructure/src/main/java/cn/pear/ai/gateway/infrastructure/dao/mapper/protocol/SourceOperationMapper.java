package cn.pear.ai.gateway.infrastructure.dao.mapper.protocol;

import cn.pear.ai.gateway.domain.protocol.model.valobj.RegisteredOperation;
import cn.pear.ai.gateway.infrastructure.dao.po.protocol.SourceOperationPO;

import java.util.List;

/**
 * 访问 mcp_source_operation 及相关业务查询。
 *
 * @author LTWind
 * @date 2026/11/21
 */
public interface SourceOperationMapper {
    List<RegisteredOperation> operations(long sourceId);

    List<RegisteredOperation> unpublishedOperations(long sourceId);

    void markAbsent(long sourceId);

    int insertOperation(SourceOperationPO row);

    int updateOperation(SourceOperationPO row);
}
