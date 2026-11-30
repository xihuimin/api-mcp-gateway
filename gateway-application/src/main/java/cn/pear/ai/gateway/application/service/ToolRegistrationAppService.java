package cn.pear.ai.gateway.application.service;

import cn.pear.ai.gateway.application.command.ImportOpenApiCommand;
import cn.pear.ai.gateway.domain.constant.BizErrorCodeEnum;
import cn.pear.ai.gateway.domain.exception.BizException;
import cn.pear.ai.gateway.domain.model.source.OpenApiPublication;
import cn.pear.ai.gateway.domain.model.tool.ToolExecution;
import cn.pear.ai.gateway.domain.repository.ApiSourceRepository;
import cn.pear.ai.gateway.domain.repository.ToolRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

/**
 * 管理原子发布和调用配置读快照的事务边界。
 *
 * @author LTWind
 * @date 2026/11/20
 */
@Service
public class ToolRegistrationAppService {
    private final ApiSourceRepository apiSourceRepository;
    private final ToolRepository toolRepository;

    public ToolRegistrationAppService(ApiSourceRepository apiSourceRepository, ToolRepository toolRepository) {
        this.apiSourceRepository = apiSourceRepository;
        this.toolRepository = toolRepository;
    }

    /**
     * 在调用事务内发布来源原文及完整操作定义。
     *
     * @param command 含用户、网关、来源及原文的发布命令
     * @param publication 事务外解析并通过校验的发布数据
     */
    @Transactional
    public void publish(ImportOpenApiCommand command, OpenApiPublication publication) {
        boolean published =
                apiSourceRepository.publishIfOwned(
                        command.userId(),
                        command.gateway(),
                        command.code(),
                        command.name(),
                        command.specification(),
                        command.baseUrl(),
                        publication);
        if (!published) {
            throw new BizException(BizErrorCodeEnum.FORBIDDEN);
        }
    }

    /**
     * 在同一可重复读快照中读取工具、目标与请求绑定。
     * 调用方在此方法返回、读事务结束后使用该快照发送下游 HTTP 请求。
     *
     * @param gateway 网关标识
     * @param name 已发布的工具名
     * @return 当前可用工具的执行快照，找不到可用工具时为空
     */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public Optional<ToolExecution> snapshot(String gateway, String name) {
        return toolRepository.find(gateway, name);
    }
}
