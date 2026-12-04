package cn.pear.ai.gateway;

import cn.pear.ai.gateway.application.access.service.AccessAppService;
import cn.pear.ai.gateway.domain.support.model.valobj.EnableStatusEnum;
import cn.pear.ai.gateway.interfaces.web.filter.AdminSession;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 在独立测试库验证管理端删除凭据时的归属、网关授权和历史调用记录。
 *
 * @author LTWind
 * @date 2026/12/04
 */
@SpringBootTest
@AutoConfigureMockMvc
@EnabledIfSystemProperty(named = "gateway.test.mysql.port", matches = "[0-9]+")
@Transactional
class ApiKeyDeletionTest {
    @Autowired MockMvc mvc;
    @Autowired AccessAppService access;
    @Autowired JdbcTemplate db;

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry properties) {
        properties.add("spring.datasource.url", () -> "jdbc:mysql://127.0.0.1:"
                + Integer.getInteger("gateway.test.mysql.port") + "/mcp_verify");
        properties.add("spring.datasource.username", () -> "root");
        properties.add("spring.datasource.password", () -> "");
    }

    @ParameterizedTest
    @ValueSource(strings = {"active", "expired", "revoked"})
    void deletesOnlyOwnedKeysAndKeepsAuditHistory(String state) throws Exception {
        long owner = account();
        long other = account();
        String first = access.createGateway(owner, "orders", "", "1", EnableStatusEnum.fromCode(1));
        String second = access.createGateway(owner, "stock", "", "1", EnableStatusEnum.fromCode(1));
        var key = access.createKey(owner, state, List.of(first, second),
                state.equals("expired") ? LocalDateTime.of(2000, 1, 1, 0, 0) : null, null);
        if (state.equals("revoked")) {
            db.update("UPDATE mcp_user_api_key SET status = 0 WHERE id = ?", key.id());
        }
        String trace = UUID.randomUUID().toString();
        db.update("INSERT INTO mcp_tool_call_log(trace_id, gateway_id, api_key_id, status) VALUES (?, ?, ?, 'SUCCESS')",
                trace, first, key.id());

        String path = "/admin/keys/" + key.id();
        mvc.perform(delete(path)).andExpect(status().isUnauthorized());
        mvc.perform(delete(path).sessionAttr(AdminSession.USER_ID_ATTRIBUTE, other)).andExpect(status().isForbidden());
        assertThat(access.scope(owner, key.id())).containsExactlyInAnyOrder(first, second);

        mvc.perform(delete(path).sessionAttr(AdminSession.USER_ID_ATTRIBUTE, owner))
                .andExpect(status().isOk()).andExpect(jsonPath("$.code").value("00000"));
        mvc.perform(get("/admin/keys").sessionAttr(AdminSession.USER_ID_ATTRIBUTE, owner))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data").isEmpty());
        assertThat(db.queryForObject("SELECT COUNT(*) FROM mcp_user_api_key_gateway WHERE api_key_id=?",
                Long.class, key.id())).isZero();
        assertThat(db.queryForObject("SELECT status FROM mcp_tool_call_log WHERE trace_id=? AND api_key_id=?",
                String.class, trace, key.id())).isEqualTo("SUCCESS");
        mvc.perform(delete(path).sessionAttr(AdminSession.USER_ID_ATTRIBUTE, owner)).andExpect(status().isForbidden());
        mvc.perform(post("/mcp/" + first).header("Authorization", "Bearer " + key.key())
                .contentType("application/json").content("{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"ping\"}"))
                .andExpect(status().isUnauthorized());
    }

    private long account() {
        String username = UUID.randomUUID().toString();
        String password = UUID.randomUUID().toString();
        access.provision(username, password);
        return access.login(username, password);
    }
}
