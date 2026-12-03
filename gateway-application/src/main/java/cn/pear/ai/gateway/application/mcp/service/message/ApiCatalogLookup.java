package cn.pear.ai.gateway.application.mcp.service.message;

import cn.pear.ai.gateway.application.mcp.service.McpEndpointReadAppService;
import cn.pear.ai.gateway.domain.mcp.adapter.port.McpToolContentCodec;
import cn.pear.ai.gateway.domain.mcp.model.valobj.CatalogCursor;
import cn.pear.ai.gateway.domain.mcp.model.valobj.McpClientIdentity;
import cn.pear.ai.gateway.domain.mcp.model.valobj.CatalogEndpoint;
import cn.pear.ai.gateway.domain.mcp.model.valobj.CatalogEndpointDetail;
import cn.pear.ai.gateway.domain.mcp.model.valobj.EndpointSearch;
import cn.pear.ai.gateway.domain.mcp.model.valobj.GenericMcpTools;
import cn.pear.ai.gateway.domain.protocol.exception.InvalidToolArgumentsException;
import cn.pear.ai.gateway.domain.support.model.valobj.CallToolStatusEnum;
import cn.pear.ai.gateway.domain.support.model.valobj.ToolCallOutcome;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * 将 get_api_info 的三种查询转换成调用方可见的目录结果。
 *
 * @author LTWind
 * @date 2026/12/03
 */
@Service
@RequiredArgsConstructor
public class ApiCatalogLookup {
    private static final Set<String> SEARCH_FIELDS = Set.of("source", "keyword", "tag", "limit", "cursor");
    private final McpEndpointReadAppService mcpEndpointReadAppService;
    private final McpToolContentCodec mcpToolContentCodec;

    /**
     * 在逐请求鉴权得到的网关范围内列来源、搜索或读取详情。
     *
     * @param client 本次请求已鉴权的调用方
     * @param args get_api_info 的工具实参
     * @return 目录结果或不可用端点提示
     * @throws InvalidToolArgumentsException 查询条件无效
     */
    public ToolCallOutcome lookup(McpClientIdentity client, Map<String, Object> args) {
        Map<String, Object> result;
        if (args.isEmpty()) {
            result = Map.of("sources", mcpEndpointReadAppService.listSources(client));
        } else if (args.containsKey("endpoint_id")) {
            if (args.size() != 1) {
                throw new InvalidToolArgumentsException("endpoint_id: use this field alone to request details");
            }
            long id = GenericMcpTools.endpointId(args.get("endpoint_id"));
            Optional<CatalogEndpointDetail> found = mcpEndpointReadAppService.getDetail(client, id);
            if (found.isEmpty()) {
                return ToolCallOutcome.unavailableEndpoint();
            }
            CatalogEndpointDetail detail = found.orElseThrow();
            result = summary(detail.endpoint());
            result.put("inputSchema", detail.inputSchema());
            result.put("bindings", detail.bindings());
            if (!detail.responses().isEmpty()) {
                result.put("responses", detail.responses());
            }
        } else {
            result = search(client, args);
        }
        return new ToolCallOutcome(CallToolStatusEnum.SUCCESS, mcpToolContentCodec.text(result));
    }

    private Map<String, Object> search(McpClientIdentity client, Map<String, Object> args) {
        if (!SEARCH_FIELDS.containsAll(args.keySet())) {
            throw new InvalidToolArgumentsException("Use source, keyword, tag, limit or cursor to search endpoints");
        }
        boolean continuing = args.containsKey("cursor");
        EndpointSearch previous = continuing ? readCursor(client.gateway(), args.get("cursor"))
                : new EndpointSearch(null, null, null, 0, GenericMcpTools.DEFAULT_LIMIT);
        String source = filter(args, "source", previous.source());
        String keyword = filter(args, "keyword", previous.keyword());
        String tag = filter(args, "tag", previous.tag());
        if (continuing && (!Objects.equals(source, previous.source()) || !Objects.equals(keyword, previous.keyword())
                || !Objects.equals(tag, previous.tag()))) {
            throw new InvalidToolArgumentsException("cursor: start a new search when changing filters");
        }
        EndpointSearch query = new EndpointSearch(source, keyword, tag, previous.after(),
                limit(args.getOrDefault("limit", previous.limit())));
        List<CatalogEndpoint> rows = mcpEndpointReadAppService.search(client, query);
        List<CatalogEndpoint> page = rows.subList(0, Math.min(query.limit(), rows.size()));
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("endpoints", page.stream().map(this::summary).toList());
        if (rows.size() > page.size()) {
            CatalogEndpoint last = page.get(page.size() - 1);
            CatalogCursor cursor = new CatalogCursor(client.gateway(), new EndpointSearch(query.source(), query.keyword(), query.tag(),
                    last.id(), query.limit()));
            result.put("next_cursor", mcpToolContentCodec.encodeCursor(cursor));
        }
        return result;
    }

    private Map<String, Object> summary(CatalogEndpoint endpoint) {
        return new LinkedHashMap<>(Map.of("endpoint_id", Long.toString(endpoint.id()), "source", endpoint.source(),
                "method", endpoint.method(), "path", endpoint.path(), "description", endpoint.description()));
    }

    private static String filter(Map<String, Object> args, String key, String fallback) {
        if (!args.containsKey(key) && fallback == null) {
            return null;
        }
        if (args.getOrDefault(key, fallback) instanceof String value && !value.isBlank()
                && value.codePointCount(0, value.length()) <= GenericMcpTools.MAX_FILTER_LENGTH) {
            return value;
        }
        throw new InvalidToolArgumentsException(key + ": supply a non-blank string of up to "
                + GenericMcpTools.MAX_FILTER_LENGTH + " characters");
    }

    private static int limit(Object raw) {
        if (raw instanceof Number number) {
            try {
                int value = new BigDecimal(number.toString()).intValueExact();
                if (value >= 1 && value <= GenericMcpTools.MAX_LIMIT) {
                    return value;
                }
            } catch (ArithmeticException | NumberFormatException invalid) {
                // 非整数与超出范围的值使用同一公开修正提示。
            }
        }
        throw new InvalidToolArgumentsException("limit: supply an integer between 1 and " + GenericMcpTools.MAX_LIMIT);
    }

    private EndpointSearch readCursor(String gateway, Object raw) {
        if (raw instanceof String text && text.length() <= GenericMcpTools.MAX_CURSOR_LENGTH) {
            Optional<EndpointSearch> position = mcpToolContentCodec.decodeCursor(text)
                    .filter(cursor -> gateway.equals(cursor.gateway()))
                    .map(CatalogCursor::query)
                    .filter(query -> query.after() > 0);
            if (position.isPresent()) {
                return position.orElseThrow();
            }
        }
        throw new InvalidToolArgumentsException("cursor: supply next_cursor from a search in this gateway");
    }
}
