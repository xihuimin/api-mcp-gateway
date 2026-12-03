package cn.pear.ai.gateway.infrastructure.dao.mapper.protocol;

import cn.pear.ai.gateway.infrastructure.dao.po.protocol.RequestBindingPO;

import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 访问 mcp_request_binding 及相关业务查询。
 *
 * @author LTWind
 * @date 2026/11/21
 */
public interface RequestBindingMapper {
    List<RequestBindingPO> bindings(long operationId);

    void deleteBindings(long operationId);

    void insertBindings(@Param("rows") List<RequestBindingPO> rows);
}
