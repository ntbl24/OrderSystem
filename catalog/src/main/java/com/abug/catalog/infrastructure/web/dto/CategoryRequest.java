package com.abug.catalog.infrastructure.web.dto;

import jakarta.validation.constraints.NotBlank;
import java.util.UUID;

public record CategoryRequest(
        @NotBlank String name,
        @NotBlank String handle,
        String description,
        UUID parentId
) {}
