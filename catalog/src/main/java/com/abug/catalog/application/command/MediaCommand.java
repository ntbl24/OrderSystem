package com.abug.catalog.application.command;

import com.abug.catalog.domain.MediaType;
import java.util.UUID;

public record MediaCommand(UUID variantId, String resourceReference, String url, MediaType mediaType,
                           Integer position, Boolean thumbnail) {}
