package com.abug.identity.slice.web;

import com.abug.identity.IdentityFixtures;
import com.abug.identity.application.port.in.RoleUseCase;
import com.abug.identity.common.exception.ErrorCode;
import com.abug.identity.common.exception.GlobalExceptionHandler;
import com.abug.identity.infrastructure.configuration.CustomJwtDecoder;
import com.abug.identity.infrastructure.configuration.SecurityConfig;
import com.abug.identity.infrastructure.web.controller.RoleController;
import com.abug.identity.infrastructure.web.dto.RoleRequest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.Set;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(RoleController.class)
@Import({SecurityConfig.class, GlobalExceptionHandler.class})
class RoleControllerTest {
    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private RoleUseCase roleUseCase;

    @MockitoBean
    private CustomJwtDecoder customJwtDecoder;

    @Test
    void getAll_withoutAuthentication_shouldReturn401() throws Exception {
        // When / Then
        mockMvc.perform(get("/role"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(ErrorCode.UNAUTHENTICATED.getCode()));
    }

    @Test
    @WithMockUser
    void create_whenAuthenticated_shouldReturn200AndRole() throws Exception {
        // Given
        var request = new RoleRequest("USER", "Customer", Set.of("READ_PROFILE"));
        when(roleUseCase.create(any())).thenReturn(IdentityFixtures.aUserRole());

        // When / Then
        mockMvc.perform(post("/role")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.name").value("USER"))
                .andExpect(jsonPath("$.data.permissions[0].name").value("READ_PROFILE"));
    }

    @Test
    @WithMockUser
    void getAll_whenAuthenticated_shouldReturn200AndList() throws Exception {
        // Given
        when(roleUseCase.getAll()).thenReturn(List.of(IdentityFixtures.aUserRole()));

        // When / Then
        mockMvc.perform(get("/role"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].name").value("USER"));
    }

    @Test
    @WithMockUser
    void delete_whenAuthenticated_shouldReturn200AndDelegate() throws Exception {
        // When / Then
        mockMvc.perform(delete("/role/{role}", "USER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        verify(roleUseCase).delete("USER");
    }
}

