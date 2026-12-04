package cn.pear.ai.gateway;

import static org.hamcrest.Matchers.nullValue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import cn.pear.ai.gateway.application.access.service.impl.AccessAppServiceImpl;
import cn.pear.ai.gateway.domain.access.adapter.port.PasswordHashPort;
import cn.pear.ai.gateway.domain.access.adapter.repository.AccountRepository;
import cn.pear.ai.gateway.domain.access.adapter.repository.ApiKeyRepository;
import cn.pear.ai.gateway.domain.access.model.valobj.ApiKeySummary;
import cn.pear.ai.gateway.domain.access.service.impl.AccountAuthenticationServiceImpl;
import cn.pear.ai.gateway.domain.access.service.impl.ApiKeyAuthorizationServiceImpl;
import cn.pear.ai.gateway.domain.access.service.GatewayManagementService;
import cn.pear.ai.gateway.domain.support.model.valobj.ToolCallQuotaDefaults;
import cn.pear.ai.gateway.interfaces.web.controller.ApiKeyController;
import cn.pear.ai.gateway.interfaces.web.controller.GatewayGlobalException;
import cn.pear.ai.gateway.interfaces.web.filter.AdminSession;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

/**
 * 验证配额管理的会话、归属、整数边界和恢复默认。
 *
 * @author LTWind
 * @date 2026/11/25
 */
class AdminRateLimitTest {
    private static final String KEY_QUOTA = "/admin/keys/9/rate-limit";
    private final ApiKeyRepository keys = mock(ApiKeyRepository.class);
    private final MockHttpSession session = new MockHttpSession();
    private MockMvc mvc;

    @BeforeEach
    void setup() {
        var accounts = mock(AccountRepository.class);
        when(accounts.active(1L)).thenReturn(true);
        var access = new AccessAppServiceImpl(
                new AccountAuthenticationServiceImpl(accounts, mock(PasswordHashPort.class)),
                new ApiKeyAuthorizationServiceImpl(keys), mock(GatewayManagementService.class), new ToolCallQuotaDefaults(72));
        session.setAttribute(AdminSession.USER_ID_ATTRIBUTE, 1L);
        mvc = MockMvcBuilders.standaloneSetup(new ApiKeyController(access))
                .setControllerAdvice(new GatewayGlobalException())
                .addInterceptors(new AdminSession(access))
                .build();
    }

    @Test
    void servesActualDefaultsToAuthenticatedManagers() throws Exception {
        mvc.perform(get("/admin/rate-limits/defaults")).andExpect(status().isUnauthorized());
        mvc.perform(get("/admin/rate-limits/defaults").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.keyPerHour").value(72));
    }

    @Test
    void listsEffectiveQuotasForDefaultCustomAndZeroLimits() throws Exception {
        when(keys.keys(1L)).thenReturn(List.of(
                new ApiKeySummary(9L, "default", "mcp_default", null, 1, null),
                new ApiKeySummary(10L, "custom", "mcp_custom", null, 1, 25L),
                new ApiKeySummary(11L, "blocked", "mcp_blocked", null, 1, 0L)));

        mvc.perform(get("/admin/keys").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].rateLimitPerHour").value(nullValue()))
                .andExpect(jsonPath("$.data[0].effectiveRateLimitPerHour").value(72))
                .andExpect(jsonPath("$.data[1].effectiveRateLimitPerHour").value(25))
                .andExpect(jsonPath("$.data[2].effectiveRateLimitPerHour").value(0));
    }

    @Test
    void validatesQuotaAndSupportsExplicitReset() throws Exception {
        for (String invalid : List.of("{}", "{\"rateLimitPerHour\":-1}", "{\"rateLimitPerHour\":1.5}",
                "{\"rateLimitPerHour\":4294967296}")) {
            mvc.perform(put(KEY_QUOTA).session(session).contentType(MediaType.APPLICATION_JSON).content(invalid))
                    .andExpect(status().isBadRequest());
        }
        verifyNoInteractions(keys);
        when(keys.setRateLimit(1L, 9L, 4_294_967_295L)).thenReturn(true);
        when(keys.setRateLimit(1L, 9L, null)).thenReturn(true);

        mvc.perform(put(KEY_QUOTA).session(session).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rateLimitPerHour\":4294967295}"))
                .andExpect(status().isOk());
        mvc.perform(put(KEY_QUOTA).session(session).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rateLimitPerHour\":null}"))
                .andExpect(status().isOk());
        verify(keys).setRateLimit(1L, 9L, 4_294_967_295L);
        verify(keys).setRateLimit(1L, 9L, null);
    }

    @Test
    void allowsZeroQuotaOnlyForOwnedKeys() throws Exception {
        String zero = "{\"rateLimitPerHour\":0}";
        mvc.perform(put(KEY_QUOTA).session(session).contentType(MediaType.APPLICATION_JSON).content(zero))
                .andExpect(status().isForbidden());
        when(keys.setRateLimit(1L, 9L, 0L)).thenReturn(true);
        mvc.perform(put(KEY_QUOTA).session(session).contentType(MediaType.APPLICATION_JSON).content(zero))
                .andExpect(status().isOk());
    }

    @Test
    void createsAKeyWithAnOptionalQuota() throws Exception {
        mvc.perform(post("/admin/keys").session(session).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"test\",\"gateways\":[],\"rateLimitPerHour\":20}"))
                .andExpect(status().isOk());
        mvc.perform(post("/admin/keys").session(session).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"test\",\"gateways\":[]}"))
                .andExpect(status().isOk());
        verify(keys).createKey(eq(1L), eq("test"), any(), any(), isNull(), eq(List.of()), eq(20L));
        verify(keys).createKey(eq(1L), eq("test"), any(), any(), isNull(), eq(List.of()), isNull());
    }
}
