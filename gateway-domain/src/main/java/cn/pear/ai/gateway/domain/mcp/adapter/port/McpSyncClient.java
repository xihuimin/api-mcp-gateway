package cn.pear.ai.gateway.domain.mcp.adapter.port;

import cn.pear.ai.gateway.domain.mcp.model.valobj.McpCallResult;
import cn.pear.ai.gateway.domain.mcp.model.valobj.McpTool;

import java.util.List;

/**
 * 通过 MCP 端点建立调试会话。
 *
 * @author LTWind
 * @date 2026/11/25
 */
public interface McpSyncClient {
    /**
     * 完成初始化并打开当前网关的会话。
     *
     * @param gateway 用户已拥有的网关标识
     * @param apiKey 仅供 MCP HTTP 请求鉴权使用的完整 Key
     * @return 能发现和调用工具的会话
     */
    Session open(String gateway, String apiKey);

    /**
     * 保存单个调试回合所用的 MCP 会话。
     *
     * @author LTWind
     * @date 2026/11/25
     */
    interface Session extends AutoCloseable {
        /**
         * 读取当前会话能够发现的工具。
         *
         * @return 当前会话可发现的已发布工具
         */
        List<McpTool> tools();

        /**
         * 使用当前会话调用工具。
         *
         * @param name MCP 工具名
         * @param arguments JSON 编码的 MCP 参数对象
         * @return 本次调用的结果和诊断信息
         */
        McpCallResult call(String name, String arguments);

        /** 尝试结束远程会话，将通信异常交给会话 TTL 兜底。 */
        @Override
        void close();
    }
}
