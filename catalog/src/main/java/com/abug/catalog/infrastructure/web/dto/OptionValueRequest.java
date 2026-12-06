package com.abug.catalog.infrastructure.web.dto;

import jakarta.validation.constraints.NotBlank;

public record OptionValueRequest(
        @NotBlank String value,
        Integer position
) {}
