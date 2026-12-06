package com.abug.catalog.domain.valueobject;

import com.abug.catalog.domain.exception.BusinessRuleViolationException;

public record MediaReference(String resourceReference, String url) {
    public MediaReference {
        if (resourceReference == null || resourceReference.isBlank()) {
            throw new BusinessRuleViolationException("Media resource reference is required");
        }
        resourceReference = resourceReference.trim();
        url = (url == null || url.isBlank()) ? null : url.trim();
    }

    public static MediaReference of(String resourceReference, String url) {
        return new MediaReference(resourceReference, url);
    }

    public String preferredDisplayUrl() {
        return url != null ? url : resourceReference;
    }
}

