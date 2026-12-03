package cn.pear.ai.gateway.infrastructure.gateway.mcp;

import cn.pear.ai.gateway.domain.mcp.adapter.port.McpToolContentCodec;
import cn.pear.ai.gateway.domain.mcp.model.valobj.CatalogCursor;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.Base64;
import java.util.Map;
import java.util.Optional;

/**
 * 编码 MCP 内容；游标沿用 URL 安全的 Base64 JSON 以支持已发出的续页标记。
 *
 * @author LTWind
 * @date 2026/12/03
 */
@Component
@RequiredArgsConstructor
public class JsonMcpToolContentCodec implements McpToolContentCodec {
    private final ObjectMapper objectMapper;

    @Override
    public String text(Map<String, ?> fields) {
        return objectMapper.valueToTree(fields).toString();
    }

    @Override
    public String encodeCursor(CatalogCursor cursor) {
        try {
            return Base64.getUrlEncoder().withoutPadding().encodeToString(objectMapper.writeValueAsBytes(cursor));
        } catch (JsonProcessingException failure) {
            throw new IllegalStateException("Could not encode catalog cursor", failure);
        }
    }

    @Override
    public Optional<CatalogCursor> decodeCursor(String token) {
        try {
            CatalogCursor cursor = objectMapper.readerFor(CatalogCursor.class)
                    .with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS).readValue(Base64.getUrlDecoder().decode(token));
            return Optional.ofNullable(cursor);
        } catch (IOException | IllegalArgumentException invalid) {
            return Optional.empty();
        }
    }
}
