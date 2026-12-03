package cn.pear.ai.gateway.domain.mcp.adapter.port;

import cn.pear.ai.gateway.domain.mcp.model.valobj.CatalogCursor;

import java.util.Map;
import java.util.Optional;

/**
 * MCP 工具结果中的 JSON 文本和目录续页标记的编码边界。
 *
 * @author LTWind
 * @date 2026/12/03
 */
public interface McpToolContentCodec {
    /** 将工具的公开字段编码为 content[].text。 */
    String text(Map<String, ?> fields);

    /** 编码目录续页标记。 */
    String encodeCursor(CatalogCursor cursor);

    /** 解码客户端返回的标记，格式错误时返回空。 */
    Optional<CatalogCursor> decodeCursor(String token);
}
