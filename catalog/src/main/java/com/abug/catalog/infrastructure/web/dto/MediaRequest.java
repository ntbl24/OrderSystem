package com.abug.catalog.infrastructure.web.dto;

import com.abug.catalog.domain.MediaType;
import jakarta.validation.constraints.NotBlank;
import java.util.UUID;

public record MediaRequest(
        UUID variantId,
        @NotBlank String resourceReference,
        String url,
        MediaType mediaType,
        Integer position,
        Boolean thumbnail
) {}
