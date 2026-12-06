package com.abug.catalog.infrastructure.web.dto;

import jakarta.validation.constraints.NotBlank;

public record ProductRequest(
        @NotBlank String title,
        @NotBlank String handle,
        String subtitle,
        String description,
        String brand
) {}
