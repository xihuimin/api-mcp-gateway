package cn.pear.ai.gateway.application.mcp.service;

import cn.pear.ai.gateway.application.mcp.command.McpMessageCommand;
import cn.pear.ai.gateway.domain.mcp.model.valobj.McpMessageResponse;
import cn.pear.ai.gateway.domain.mcp.model.valobj.McpRequestPayload;
import cn.pear.ai.gateway.domain.support.exception.BizException;

/**
 * 编排 MCP 消息处理，向传输入口交付协议结果。
 *
 * @author LTWind
 * @date 2026/12/02
 */
public interface McpMessageAppService {
    /**
     * 按客户端身份和会话处理已校验的消息，返回协议结果。
     *
     * @param command 报文及其执行上下文
     * @return HTTP 状态、完整的 JSON-RPC 正文及本次响应头
     */
    McpMessageResponse handleMessage(McpMessageCommand command);

    /**
     * 记录鉴权阶段被拦截的工具调用。
     *
     * @param message 已解码的 MCP 消息
     * @param gateway 客户端请求的网关标识
     * @param denied 鉴权失败的原因及已识别的身份
     */
    void auditAuthorizationFailure(McpRequestPayload.Message message, String gateway, BizException denied);
}
