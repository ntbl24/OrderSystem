package com.abug.catalog.infrastructure.web.dto;

import jakarta.validation.constraints.NotBlank;

public record OptionRequest(
        @NotBlank String name,
        Integer position
) {}
