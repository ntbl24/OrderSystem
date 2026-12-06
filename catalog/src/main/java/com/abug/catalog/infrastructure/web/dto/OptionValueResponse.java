package com.abug.catalog.infrastructure.web.dto;

import com.abug.catalog.domain.model.OptionValue;
import java.util.UUID;

public record OptionValueResponse(UUID id, String value, int position) {
    public static OptionValueResponse from(OptionValue value) {
        return new OptionValueResponse(value.id().value(), value.value(), value.position());
    }
}
