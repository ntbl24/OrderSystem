package com.abug.identity.slice.web;

import com.abug.identity.IdentityFixtures;
import com.abug.identity.application.port.in.UserUseCase;
import com.abug.identity.common.exception.AppException;
import com.abug.identity.common.exception.ErrorCode;
import com.abug.identity.common.exception.GlobalExceptionHandler;
import com.abug.identity.domain.User;
import com.abug.identity.domain.UserId;
import com.abug.identity.infrastructure.configuration.CustomJwtDecoder;
import com.abug.identity.infrastructure.configuration.SecurityConfig;
import com.abug.identity.infrastructure.web.controller.UserController;
import com.abug.identity.infrastructure.web.dto.UserCreationRequest;
import com.abug.identity.infrastructure.web.dto.UserUpdateRequest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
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
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(UserController.class)
@Import({SecurityConfig.class, GlobalExceptionHandler.class})
class UserControllerTest {
    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private UserUseCase userUseCase;

    @MockitoBean
    private CustomJwtDecoder customJwtDecoder;

    @Test
    void createUser_whenPublicRegistrationValid_shouldReturn200AndUserResponse() throws Exception {
        // Given
        var request = new UserCreationRequest("customer", "Secure-password!", "customer@example.com");
        User created = IdentityFixtures.aUser();
        when(userUseCase.create(any())).thenReturn(created);

        // When / Then
        mockMvc.perform(post("/users/registration")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.id").value(created.getId().toString()))
                .andExpect(jsonPath("$.data.username").value("customer"))
                .andExpect(jsonPath("$.data.email").value("customer@example.com"));
    }

    @ParameterizedTest
    @CsvSource({
            "abc, Secure-password!, customer@example.com, USERNAME_INVALID",
            "customer, short, customer@example.com, INVALID_PASSWORD",
            "customer, Secure-password!, not-an-email, INVALID_EMAIL",
            "customer, Secure-password!, '', EMAIL_IS_REQUIRED"
    })
    void createUser_whenValidationFails_shouldReturn400WithMappedErrorCode(
            String username, String password, String email, ErrorCode expectedError) throws Exception {
        // Given
        var request = new UserCreationRequest(username, password, email);

        // When / Then
        mockMvc.perform(post("/users/registration")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value(expectedError.getCode()));
        verifyNoInteractions(userUseCase);
    }

    @Test
    void createUser_whenUserAlreadyExists_shouldReturn409() throws Exception {
        // Given
        var request = new UserCreationRequest("customer", "Secure-password!", "customer@example.com");
        when(userUseCase.create(any())).thenThrow(new AppException(ErrorCode.USER_EXISTED));

        // When / Then
        mockMvc.perform(post("/users/registration")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(ErrorCode.USER_EXISTED.getCode()));
    }

    @Test
    void getMyInfo_withoutAuthentication_shouldReturn401() throws Exception {
        // When / Then
        mockMvc.perform(get("/users/my-info"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(ErrorCode.UNAUTHENTICATED.getCode()));
    }

    @Test
    @WithMockUser(roles = "USER")
    void getMyInfo_whenAuthenticated_shouldReturn200AndProfile() throws Exception {
        // Given
        User user = IdentityFixtures.aUser();
        when(userUseCase.getMyInfo()).thenReturn(user);

        // When / Then
        mockMvc.perform(get("/users/my-info"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.username").value("customer"));
    }

    @Test
    @WithMockUser(roles = "USER")
    void getUsers_whenUserRole_shouldReturn403() throws Exception {
        // When / Then
        mockMvc.perform(get("/users"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(ErrorCode.UNAUTHORIZED.getCode()));
        verifyNoInteractions(userUseCase);
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void getUsers_whenAdminRole_shouldReturn200AndUsers() throws Exception {
        // Given
        when(userUseCase.getUsers()).thenReturn(List.of(IdentityFixtures.aUser()));

        // When / Then
        mockMvc.perform(get("/users"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].username").value("customer"));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void getUser_whenAdminRole_shouldReturn200AndUser() throws Exception {
        // Given
        User user = IdentityFixtures.aUser();
        when(userUseCase.getUser(user.getId())).thenReturn(user);

        // When / Then
        mockMvc.perform(get("/users/{userId}", user.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(user.getId().toString()));
    }

    @Test
    @WithMockUser(roles = "USER")
    void deleteUser_whenUserRole_shouldReturn403() throws Exception {
        // When / Then
        mockMvc.perform(delete("/users/{userId}", IdentityFixtures.DEFAULT_USER_ID.toString()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(ErrorCode.UNAUTHORIZED.getCode()));
        verifyNoInteractions(userUseCase);
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void deleteUser_whenAdminRole_shouldReturn200AndDelete() throws Exception {
        // Given
        UserId id = IdentityFixtures.DEFAULT_USER_ID;

        // When / Then
        mockMvc.perform(delete("/users/{userId}", id.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        verify(userUseCase).deleteUser(id);
    }

    @Test
    @WithMockUser(roles = "USER")
    void updateUser_whenAuthenticated_shouldReturn200AndUpdatedUser() throws Exception {
        // Given
        UserId id = IdentityFixtures.DEFAULT_USER_ID;
        var request = new UserUpdateRequest("New-password!", List.of("USER"));
        when(userUseCase.updateUser(eq(id), any())).thenReturn(IdentityFixtures.aUser());

        // When / Then
        mockMvc.perform(put("/users/{userId}", id.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(id.toString()));
    }
}

