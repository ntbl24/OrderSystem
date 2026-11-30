package com.abug.identity.slice.web;

import com.abug.identity.IdentityFixtures;
import com.abug.identity.application.port.in.PermissionUseCase;
import com.abug.identity.common.exception.ErrorCode;
import com.abug.identity.common.exception.GlobalExceptionHandler;
import com.abug.identity.infrastructure.configuration.CustomJwtDecoder;
import com.abug.identity.infrastructure.configuration.SecurityConfig;
import com.abug.identity.infrastructure.web.controller.PermissionController;
import com.abug.identity.infrastructure.web.dto.PermissionRequest;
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

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(PermissionController.class)
@Import({SecurityConfig.class, GlobalExceptionHandler.class})
class PermissionControllerTest {
    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private PermissionUseCase permissionUseCase;

    @MockitoBean
    private CustomJwtDecoder customJwtDecoder;

    @Test
    void getAll_withoutAuthentication_shouldReturn401() throws Exception {
        // When / Then
        mockMvc.perform(get("/permissions"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(ErrorCode.UNAUTHENTICATED.getCode()));
    }

    @Test
    @WithMockUser
    void create_whenAuthenticated_shouldReturn200AndPermission() throws Exception {
        // Given
        var request = new PermissionRequest("READ_PROFILE", "Read profile");
        when(permissionUseCase.create(any())).thenReturn(IdentityFixtures.aPermission());

        // When / Then
        mockMvc.perform(post("/permissions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.name").value("READ_PROFILE"))
                .andExpect(jsonPath("$.data.description").value("Read profile"));
    }

    @Test
    @WithMockUser
    void getAll_whenAuthenticated_shouldReturn200AndList() throws Exception {
        // Given
        when(permissionUseCase.getAll()).thenReturn(List.of(IdentityFixtures.aPermission()));

        // When / Then
        mockMvc.perform(get("/permissions"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].name").value("READ_PROFILE"));
    }

    @Test
    @WithMockUser
    void delete_whenAuthenticated_shouldReturn200AndDelegate() throws Exception {
        // When / Then
        mockMvc.perform(delete("/permissions/{permission}", "READ_PROFILE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        verify(permissionUseCase).delete("READ_PROFILE");
    }
}

