package cn.pear.ai.gateway.domain.support.service;

import cn.pear.ai.gateway.domain.support.model.valobj.ToolCallOutcome;

import java.util.Optional;

/**
 * 在工具执行前按已授权 Key 的额度请求一次调用配额。
 *
 * @author LTWind
 * @date 2026/12/02
 */
public interface ToolCallQuotaService {
    /** 原子申请本次调用的额度。获准时返回空，否则返回超额或额度存储不可用的结果。 */
    Optional<ToolCallOutcome> acquire(long keyId, Long hourlyLimit);
}
