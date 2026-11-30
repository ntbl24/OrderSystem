package com.abug.identity.slice.web;

import com.abug.identity.IdentityFixtures;
import com.abug.identity.application.dto.IntrospectResult;
import com.abug.identity.application.port.in.AuthenticationUseCase;
import com.abug.identity.application.port.in.IntrospectUseCase;
import com.abug.identity.application.port.in.LogoutUserCase;
import com.abug.identity.application.port.in.RefreshTokenUseCase;
import com.abug.identity.common.exception.AppException;
import com.abug.identity.common.exception.ErrorCode;
import com.abug.identity.common.exception.GlobalExceptionHandler;
import com.abug.identity.infrastructure.configuration.CustomJwtDecoder;
import com.abug.identity.infrastructure.configuration.SecurityConfig;
import com.abug.identity.infrastructure.web.controller.AuthenticationController;
import com.abug.identity.infrastructure.web.dto.AuthenticationRequest;
import com.abug.identity.infrastructure.web.dto.IntrospectRequest;
import com.abug.identity.infrastructure.web.dto.LogoutRequest;
import com.abug.identity.infrastructure.web.dto.RefreshRequest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.ObjectMapper;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AuthenticationController.class)
@Import({SecurityConfig.class, GlobalExceptionHandler.class})
class AuthenticationControllerTest {
    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private AuthenticationUseCase authenticate;

    @MockitoBean
    private IntrospectUseCase introspect;

    @MockitoBean
    private RefreshTokenUseCase refresh;

    @MockitoBean
    private LogoutUserCase logout;

    @MockitoBean
    private CustomJwtDecoder customJwtDecoder;

    @Test
    void authenticate_withValidCredentials_shouldReturn200AndToken() throws Exception {
        // Given
        var request = new AuthenticationRequest("customer", "Secure-password!");
        when(authenticate.authenticate("customer", "Secure-password!")).thenReturn("jwt-token");

        // When / Then
        mockMvc.perform(post("/auth/token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.token").value("jwt-token"));
    }

    @Test
    void authenticate_whenPasswordIncorrect_shouldReturn401() throws Exception {
        // Given
        var request = new AuthenticationRequest("customer", "wrong");
        when(authenticate.authenticate("customer", "wrong"))
                .thenThrow(new AppException(ErrorCode.UNAUTHENTICATED));

        // When / Then
        mockMvc.perform(post("/auth/token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value(ErrorCode.UNAUTHENTICATED.getCode()));
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"username\":\"\",\"password\":\"secret\"}", "{\"username\":\"customer\",\"password\":\"\"}"})
    void authenticate_withInvalidRequest_shouldReturn400(String body) throws Exception {
        // When / Then
        mockMvc.perform(post("/auth/token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value(ErrorCode.INVALID_INPUT.getCode()));
        verifyNoInteractions(authenticate);
    }

    @Test
    void introspect_withValidToken_shouldReturn200AndUserId() throws Exception {
        // Given
        var request = new IntrospectRequest("valid-token");
        when(introspect.introspect(any()))
                .thenReturn(new IntrospectResult(true, IdentityFixtures.DEFAULT_USER_ID));

        // When / Then
        mockMvc.perform(post("/auth/introspect")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.valid").value(true))
                .andExpect(jsonPath("$.data.userId").value(IdentityFixtures.DEFAULT_USER_ID.toString()));
    }

    @Test
    void refresh_withValidToken_shouldReturn200AndNewToken() throws Exception {
        // Given
        var request = new RefreshRequest("old-token");
        when(refresh.refresh("old-token")).thenReturn("new-token");

        // When / Then
        mockMvc.perform(post("/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.token").value("new-token"));
    }

    @Test
    void logout_withValidToken_shouldReturn200AndDelegateToUseCase() throws Exception {
        // Given
        var request = new LogoutRequest("token-to-revoke");

        // When / Then
        mockMvc.perform(post("/auth/logout")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        verify(logout).logout("token-to-revoke");
    }
}

