package com.carequeue.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.carequeue.common.ClockProvider;
import com.carequeue.common.CookieUtils;
import com.carequeue.dto.response.AuthResponse;
import com.carequeue.dto.response.UserResponse;
import com.carequeue.entity.AccountStatus;
import com.carequeue.exception.GlobalExceptionHandler;
import com.carequeue.security.JwtAuthenticationFilter;
import com.carequeue.service.AuthService;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseCookie;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(
        controllers = AuthController.class,
        excludeFilters = @ComponentScan.Filter(type = FilterType.ASSIGNABLE_TYPE, classes = JwtAuthenticationFilter.class)
)
@AutoConfigureMockMvc(addFilters = false)
@Import({GlobalExceptionHandler.class, ClockProvider.class})
class AuthControllerTest {

    @Autowired private MockMvc mockMvc;
    @MockitoBean private AuthService authService;
    @MockitoBean private CookieUtils cookieUtils;

    @Test
    void loginReturnsAccessTokenAndSetsCookie() throws Exception {
        UserResponse user = new UserResponse(
                UUID.randomUUID(), "Admin", "admin@carequeue.local", null, AccountStatus.ACTIVE, List.of("ADMIN")
        );
        AuthResponse auth = new AuthResponse("jwt-token", "Bearer", 900L, user);
        when(authService.login(any(), any(), any())).thenReturn(new AuthService.IssuedAuth(auth, "raw-refresh"));
        when(cookieUtils.buildRefreshCookie("raw-refresh")).thenReturn(
                ResponseCookie.from("cq_refresh_token", "raw-refresh").path("/api/v1/auth").build()
        );

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"admin@carequeue.local\",\"password\":\"Admin@12345\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").value("jwt-token"))
                .andExpect(jsonPath("$.user.roles[0]").value("ADMIN"));
    }

    @Test
    void loginValidationFailureReturnsUniformErrorEnvelope() throws Exception {
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"not-an-email\",\"password\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.data").isEmpty())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.error.details.email").exists())
                .andExpect(jsonPath("$.error.details.password").exists())
                .andExpect(jsonPath("$.timestamp").exists());
    }
}
