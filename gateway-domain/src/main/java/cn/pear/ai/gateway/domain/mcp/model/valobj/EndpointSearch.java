package cn.pear.ai.gateway.domain.mcp.model.valobj;

/**
 * 在已授权网关内按端点 ID 升序查找下一页。
 *
 * @param after 上一页最后一个端点的 ID，首页为零
 * @param limit 调用方请求的页大小，仓储多取一行判断是否有下一页
 * @author LTWind
 * @date 2026/12/03
 */
public record EndpointSearch(String source, String keyword, String tag, long after, int limit) {}
