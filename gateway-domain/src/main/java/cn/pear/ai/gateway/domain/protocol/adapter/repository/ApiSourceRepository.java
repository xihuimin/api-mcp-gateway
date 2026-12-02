package cn.pear.ai.gateway.domain.protocol.adapter.repository;

import cn.pear.ai.gateway.domain.protocol.model.valobj.OperationPublication;
import cn.pear.ai.gateway.domain.protocol.model.valobj.RegisteredOperation;
import cn.pear.ai.gateway.domain.protocol.model.valobj.SourcePublication;
import cn.pear.ai.gateway.domain.protocol.model.valobj.SourceSummary;
import cn.pear.ai.gateway.domain.protocol.model.valobj.StoredSourcePublication;

import java.util.List;
import java.util.Optional;

/**
 * 管理来源原文、发布和重导。
 *
 * @author LTWind
 * @date 2026/11/21
 */
public interface ApiSourceRepository {
    /**
     * 查询网关拥有的来源。
     *
     * @param gateway 目标网关标识
     * @return 目标网关的来源摘要
     */
    List<SourceSummary> sources(String gateway);

    /**
     * 更新来源状态和版本。
     *
     * @param gateway 目标网关标识
     * @param code 网关内稳定的来源编码
     * @param status 启用状态，1 表示启用
     * @return 找到来源并更新状态及版本时返回 true
     */
    boolean setSourceStatus(String gateway, String code, int status);

    Optional<StoredSourcePublication> lockSource(String gateway, String code);

    long insertSource(SourcePublication source);

    void updateSource(SourcePublication source);

    List<RegisteredOperation> registeredOperations(long sourceId, boolean restoreOnly);

    List<String> toolNames(String gateway);

    void saveOperations(
            String gateway, long sourceId, List<OperationPublication> changes, boolean restoreOnly);
}
