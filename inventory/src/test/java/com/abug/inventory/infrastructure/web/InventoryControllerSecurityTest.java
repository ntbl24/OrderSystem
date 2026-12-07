package com.abug.inventory.infrastructure.web;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.abug.inventory.application.port.in.AvailabilityQueryUseCase;
import com.abug.inventory.application.port.in.ReservationUseCase;
import com.abug.inventory.application.port.in.StockLocationUseCase;
import com.abug.inventory.infrastructure.configuration.SecurityConfig;
import com.abug.inventory.domain.model.StockLocation;
import com.abug.inventory.domain.valueobject.Address;
import com.abug.inventory.domain.valueobject.VariantId;
import com.abug.inventory.infrastructure.web.controller.InventoryController;
import com.abug.inventory.infrastructure.web.controller.StockLocationController;
import com.abug.inventory.infrastructure.web.controller.StorefrontAvailabilityController;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(controllers = {
        StockLocationController.class,
        StorefrontAvailabilityController.class,
        InventoryController.class
})
@Import(SecurityConfig.class)
class InventoryControllerSecurityTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private JwtDecoder jwtDecoder;

    @MockitoBean
    private StockLocationUseCase locationUseCase;

    @MockitoBean
    private AvailabilityQueryUseCase availabilityQueryUseCase;

    @MockitoBean
    private ReservationUseCase reservationUseCase;

    @Test
    void createLocation_whenUnauthenticated_shouldReturn401() throws Exception {
        // When / Then
        mockMvc.perform(post("/locations")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Kho HN\",\"isDefault\":true}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void createLocation_whenNonAdmin_shouldReturn403() throws Exception {
        // When / Then
        mockMvc.perform(post("/locations")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_USER")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Kho HN\",\"isDefault\":true}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void createLocation_whenAdmin_shouldReturn201() throws Exception {
        // Given
        StockLocation created = StockLocation.create("Kho HN", Address.empty(), true, Instant.now());
        Mockito.when(locationUseCase.createLocation(Mockito.any())).thenReturn(created);

        // When / Then
        mockMvc.perform(post("/locations")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Kho HN\",\"isDefault\":true}"))
                .andExpect(status().isCreated());
    }

    @Test
    void storefrontAvailability_whenPublicGet_shouldReturn200() throws Exception {
        // Given
        UUID variantId = UUID.randomUUID();
        Mockito.when(availabilityQueryUseCase.checkVariantAvailability(new VariantId(variantId), null))
                .thenReturn(new AvailabilityQueryUseCase.AvailabilitySummary(
                        new VariantId(variantId), true, 10, List.of()));

        // When / Then
        mockMvc.perform(get("/storefront/availability/" + variantId))
                .andExpect(status().isOk());
    }

    @Test
    void internalReserve_whenMissingAuthority_shouldReturn403() throws Exception {
        // When / Then
        mockMvc.perform(post("/internal/reserve")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_USER")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reservationId\":\"res-1\",\"items\":[{\"productId\":\""
                                + UUID.randomUUID() + "\",\"quantity\":1}]}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void internalReserve_whenHasInventoryWriteAuthority_shouldReturn200() throws Exception {
        // When / Then
        mockMvc.perform(post("/internal/reserve")
                        .with(jwt().authorities(new SimpleGrantedAuthority("inventory:write")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reservationId\":\"res-1\",\"items\":[{\"productId\":\""
                                + UUID.randomUUID() + "\",\"quantity\":1}]}"))
                .andExpect(status().isOk());
    }
}

