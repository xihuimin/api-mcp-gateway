package cn.pear.ai.gateway;

import cn.pear.ai.gateway.application.mcp.command.McpMessageCommand;
import cn.pear.ai.gateway.application.mcp.service.impl.McpEndpointReadAppServiceImpl;
import cn.pear.ai.gateway.domain.access.service.ApiKeyAuthorizationService;
import cn.pear.ai.gateway.domain.support.constant.BizErrorCodeEnum;
import cn.pear.ai.gateway.domain.support.exception.BizException;
import cn.pear.ai.gateway.domain.support.model.valobj.ToolCallErrorCodeEnum;
import cn.pear.ai.gateway.domain.support.model.valobj.ToolCallOutcome;
import cn.pear.ai.gateway.application.mcp.service.message.ApiCatalogLookup;
import cn.pear.ai.gateway.infrastructure.gateway.mcp.JsonMcpToolContentCodec;
import cn.pear.ai.gateway.domain.support.service.impl.DownstreamCallServiceImpl;
import cn.pear.ai.gateway.application.mcp.service.message.impl.ToolsCallMessageHandler;
import cn.pear.ai.gateway.application.mcp.service.message.impl.ToolsListMessageHandler;
import cn.pear.ai.gateway.domain.mcp.adapter.repository.McpToolCatalogRepository;
import cn.pear.ai.gateway.domain.mcp.model.valobj.CatalogEndpoint;
import cn.pear.ai.gateway.domain.mcp.model.valobj.CatalogCursor;
import cn.pear.ai.gateway.domain.mcp.model.valobj.EndpointSearch;
import cn.pear.ai.gateway.domain.mcp.model.valobj.McpClientIdentity;
import cn.pear.ai.gateway.domain.mcp.model.valobj.McpRequestPayload;
import cn.pear.ai.gateway.domain.protocol.adapter.repository.ToolExecutionRepository;
import cn.pear.ai.gateway.domain.protocol.model.valobj.ToolBinding;
import cn.pear.ai.gateway.domain.protocol.model.valobj.ToolBindingLocationEnum;
import cn.pear.ai.gateway.domain.protocol.model.valobj.ToolExecution;
import cn.pear.ai.gateway.domain.protocol.model.valobj.ToolRequestDefinition;
import cn.pear.ai.gateway.domain.protocol.service.impl.ToolBindingServiceImpl;
import cn.pear.ai.gateway.domain.support.adapter.port.DownstreamHttpPort;
import cn.pear.ai.gateway.domain.support.model.valobj.BoundHttpRequest;
import cn.pear.ai.gateway.domain.support.model.valobj.DownstreamResult;
import cn.pear.ai.gateway.domain.support.service.ToolCallAuditService;
import cn.pear.ai.gateway.domain.support.service.ToolCallQuotaService;
import cn.pear.ai.gateway.infrastructure.gateway.protocol.JsonSchemaValidator;
import cn.pear.ai.gateway.infrastructure.gateway.protocol.JsonToolRequestMapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.ArgumentCaptor;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

/**
 * 从 MCP 消息处理器验证通用工具的分页契约、绑定以及额度和审计副作用。
 *
 * @author LTWind
 * @date 2026/12/03
 */
class GenericMcpToolsTest {
    private final ObjectMapper json = new ObjectMapper();
    private final McpClientIdentity client = new McpClientIdentity(1, 2, "shop", "Shop", null, "1", 10L);
    private final McpToolCatalogRepository catalog = mock(McpToolCatalogRepository.class);
    private final ToolExecutionRepository executions = mock(ToolExecutionRepository.class);
    private final ToolCallQuotaService quota = mock(ToolCallQuotaService.class);
    private final DownstreamHttpPort downstream = mock(DownstreamHttpPort.class);
    private final ToolCallAuditService audit = mock(ToolCallAuditService.class);
    private final ApiKeyAuthorizationService access = mock(ApiKeyAuthorizationService.class);
    private final ToolBindingServiceImpl binding = new ToolBindingServiceImpl(executions,
            new JsonToolRequestMapper(json, new JsonSchemaValidator(json)));
    private final McpEndpointReadAppServiceImpl reads = new McpEndpointReadAppServiceImpl(access, catalog, binding);
    private final JsonMcpToolContentCodec codec = new JsonMcpToolContentCodec(json);
    private final ToolsCallMessageHandler handler = new ToolsCallMessageHandler(codec,
            new ApiCatalogLookup(reads, codec), reads, quota, binding, new DownstreamCallServiceImpl(downstream), audit);

    @Test
    @DisplayName("工具定义固定，业务名称作为未知工具处理")
    void listsOnlyGenericTools() {
        JsonNode tools = json.valueToTree(new ToolsListMessageHandler().handle(
                command("tools/list", Map.of())).reply()).at("/result/tools");
        assertThat(tools.findValuesAsText("name")).containsExactly("get_api_info", "execute_api");
        assertThat(tools.get(1).at("/inputSchema/required").toString()).isEqualTo("[\"endpoint_id\",\"arguments\"]");
        assertThat(call("lookupShipping", Map.of()).at("/error/message").asText()).isEqualTo("Unknown tool");
        verify(quota).acquire(2L, 10L);
        verifyNoInteractions(catalog, executions, downstream);
    }

    @Test
    @DisplayName("目录翻页保留筛选条件和大整数 ID，最后一页无游标")
    void continuesFilteredSearchWithoutCallingDownstream() throws Exception {
        long firstId = 9007199254740993L;
        CatalogEndpoint first = new CatalogEndpoint(firstId, "orders", "GET", "/a", "物流");
        CatalogEndpoint next = new CatalogEndpoint(firstId + 1, "orders", "GET", "/b", "物流");
        when(catalog.search("shop", new EndpointSearch("orders", "物流", "shipping", 0, 1)))
                .thenReturn(List.of(first, next));
        when(catalog.search("shop", new EndpointSearch("orders", "物流", "shipping", firstId, 1)))
                .thenReturn(List.of(next));
        JsonNode page = json.readTree(call("get_api_info", Map.of("source", "orders", "keyword", "物流",
                "tag", "shipping", "limit", 1)).at("/result/content/0/text").asText());
        assertThat(page.get("endpoints")).hasSize(1);
        assertThat(page.at("/endpoints/0/endpoint_id").textValue()).isEqualTo(Long.toString(firstId));
        verify(quota).acquire(2L, 10L);
        JsonNode last = json.readTree(call("get_api_info", Map.of("cursor", page.get("next_cursor").textValue()))
                .at("/result/content/0/text").asText());
        assertThat(last.at("/endpoints/0/endpoint_id").textValue()).isEqualTo(Long.toString(next.id()));
        assertThat(last.has("next_cursor")).isFalse();
        verify(quota, times(2)).acquire(2L, 10L);
        verifyNoInteractions(executions, downstream, audit);
    }

    @ParameterizedTest
    @MethodSource("invalidToolCalls")
    @DisplayName("每次工具调用先申请一次额度，参数无效时返回字段提示并在读取端点前结束")
    void rejectsInvalidToolEnvelopes(String tool, Map<String, ?> args, String field) {
        JsonNode reply = call(tool, args);

        assertThat(reply.at("/error/code").intValue()).isEqualTo(-32602);
        assertThat(reply.at("/error/message").asText()).contains(field);
        verify(quota).acquire(client.keyId(), client.rateLimitPerHour());
        verifyNoMoreInteractions(quota);
        verifyNoInteractions(access, catalog, executions, downstream);
    }

    private static Stream<Arguments> invalidToolCalls() {
        return Stream.of(
                Arguments.of("execute_api", Map.of("endpoint_id", 42, "arguments", Map.of()), "endpoint_id"),
                Arguments.of("execute_api", Map.of("endpoint_id", "", "arguments", Map.of()), "endpoint_id"),
                Arguments.of("execute_api", Map.of("endpoint_id", "042", "arguments", Map.of()), "endpoint_id"),
                Arguments.of("execute_api", Map.of("endpoint_id", "-1", "arguments", Map.of()), "endpoint_id"),
                Arguments.of("execute_api", Map.of("endpoint_id", "9223372036854775808", "arguments", Map.of()), "endpoint_id"),
                Arguments.of("execute_api", Map.of("endpoint_id", "42"), "arguments"),
                Arguments.of("get_api_info", Map.of("limit", 0), "limit"),
                Arguments.of("get_api_info", Map.of("limit", 1.2), "limit"),
                Arguments.of("get_api_info", Map.of("cursor", "?"), "cursor"),
                Arguments.of("get_api_info", Map.of("endpoint_id", "42", "source", "orders"), "endpoint_id"),
                Arguments.of("get_api_info", Map.of("tag", 7), "tag"));
    }

    @Test
    @DisplayName("按已发布绑定直调端点，扣额一次且审计归属于实际业务端点")
    void executesAndAuditsActualEndpointOnce() {
        ToolRequestDefinition definition = publishOrder();
        when(downstream.send(eq(9L), any(), eq(definition.callOptions())))
                .thenReturn(new DownstreamResult(false, "delivered", 200));
        Map<String, Object> args = Map.of("orderNo", "A 123");
        JsonNode reply = call("execute_api", Map.of("endpoint_id", "42", "arguments", args));
        assertThat(reply.at("/result/content/0/text").asText()).isEqualTo("delivered");

        ArgumentCaptor<BoundHttpRequest> request = ArgumentCaptor.forClass(BoundHttpRequest.class);
        verify(downstream).send(eq(9L), request.capture(), eq(definition.callOptions()));
        assertThat(request.getValue().uri().getRawPath()).isEqualTo("/orders/A%20123");
        assertThat(request.getValue().headers()).contains(Map.entry("X-Source", "orders"));
        var order = inOrder(quota, access, executions);
        order.verify(quota).acquire(2L, 10L);
        order.verify(access).requireCurrentGrant(1L, 2L, "shop");
        order.verify(executions).findExecution("shop", 42L);
        ArgumentCaptor<ToolCallAuditService.Call> recorded = ArgumentCaptor.forClass(ToolCallAuditService.Call.class);
        verify(audit).record(recorded.capture(), any(), eq(args), eq(Set.of()));
        assertThat(recorded.getValue().toolId()).isEqualTo(42L);
        assertThat(recorded.getValue().toolName()).isEqualTo("lookupShipping");
        verifyNoMoreInteractions(quota, downstream, audit);
        verifyNoInteractions(catalog);
    }

    @Test
    @DisplayName("漏传和错传字段返回位置及提示，实际参数值不会写入诊断")
    void reportsFieldAndCorrectionBeforeHttp() {
        publishOrder();
        assertThat(call("execute_api", Map.of("endpoint_id", "42", "arguments", Map.of()))
                .at("/error/message").asText()).contains("arguments.orderNo", "required");
        assertThat(call("execute_api", Map.of("endpoint_id", "42", "arguments", Map.of("orderNo", 57921)))
                .at("/error/message").asText()).contains("arguments.orderNo", "string").doesNotContain("57921");
        verifyNoInteractions(downstream);
    }

    @Test
    @DisplayName("额度拒绝优先于工具参数校验、端点查询和未知工具判断")
    void rejectsBeforeResolvingAnyEndpoint() {
        when(quota.acquire(2L, 10L)).thenReturn(Optional.of(
                ToolCallOutcome.quotaFailure(ToolCallErrorCodeEnum.GATEWAY_RATE_LIMITED, 60L)));
        for (String name : List.of("execute_api", "legacyShipping")) {
            JsonNode reply = call(name, Map.of("endpoint_id", "42", "arguments", Map.of()));
            assertThat(reply.at("/result/isError").asBoolean()).isTrue();
            assertThat(reply.at("/result/content/0/text").asText()).contains("GATEWAY_RATE_LIMITED");
        }
        JsonNode catalogReply = call("get_api_info", Map.of());
        assertThat(catalogReply.at("/result/isError").asBoolean()).isTrue();
        assertThat(catalogReply.at("/result/content/0/text").asText()).contains("GATEWAY_RATE_LIMITED");
        assertThat(call("execute_api", Map.of()).at("/result/content/0/text").asText()).contains("GATEWAY_RATE_LIMITED");
        verify(quota, times(4)).acquire(2L, 10L);
        verifyNoInteractions(access, catalog, executions, downstream);
    }

    @Test
    @DisplayName("已认证身份撤权后，每种目录读取和执行都在获取端点前拒绝")
    void enforcesCurrentGrantForEveryEndpointRead() {
        doThrow(new BizException(BizErrorCodeEnum.FORBIDDEN, 1, 2)).when(access).requireCurrentGrant(1, 2, "shop");
        for (Map<String, ?> query : List.<Map<String, ?>>of(Map.of(), Map.of("source", "orders"),
                Map.of("cursor", codec.encodeCursor(new CatalogCursor(
                        "shop", new EndpointSearch(null, null, null, 42, 1)))), Map.of("endpoint_id", "42"))) {
            assertThatThrownBy(() -> call("get_api_info", query)).isInstanceOf(BizException.class);
        }
        assertThatThrownBy(() -> call("execute_api", Map.of("endpoint_id", "42", "arguments", Map.of())))
                .isInstanceOf(BizException.class);
        verifyNoInteractions(catalog, executions, downstream);
    }

    private ToolRequestDefinition publishOrder() {
        Map<String, Object> schema = Map.of("type", "object", "required", List.of("orderNo"),
                "properties", Map.of("orderNo", Map.of("type", "string")));
        ToolRequestDefinition definition = new ToolRequestDefinition("GET", "/orders/{orderNo}", "https://orders.test",
                schema, List.of(new ToolBinding("/orderNo", ToolBindingLocationEnum.PATH, "orderNo", null)),
                Map.of("headers", Map.of("X-Source", "orders")));
        when(executions.findExecution("shop", 42L)).thenReturn(Optional.of(
                new ToolExecution(42L, "lookupShipping", 9L, definition)));
        return definition;
    }

    private JsonNode call(String name, Map<String, ?> args) {
        return json.valueToTree(handler.handle(command("tools/call", Map.of("name", name, "arguments", args))).reply());
    }

    private McpMessageCommand command(String method, Map<String, ?> params) {
        McpRequestPayload payload = McpRequestPayload.fromJson(
                Map.of("jsonrpc", "2.0", "method", method, "id", 1, "params", params));
        return new McpMessageCommand(payload.message(), client, "session");
    }
}
