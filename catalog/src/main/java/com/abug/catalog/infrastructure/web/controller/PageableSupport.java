package com.abug.catalog.infrastructure.web.controller;

import java.util.Set;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

final class PageableSupport {
    private static final int MAX_PAGE_SIZE = 100;
    private static final Set<String> ALLOWED_PRODUCT_SORT_FIELDS = Set.of(
            "title", "handle", "brand", "status", "publishedAt", "createdAt", "updatedAt"
    );

    private PageableSupport() {}

    static Pageable productPageable(Pageable pageable) {
        int size = Math.min(MAX_PAGE_SIZE, Math.max(1, pageable.getPageSize()));
        Sort sort = pageable.getSort();
        for (Sort.Order order : sort) {
            if (!ALLOWED_PRODUCT_SORT_FIELDS.contains(order.getProperty())) {
                throw new IllegalArgumentException("Unsupported sort field: " + order.getProperty());
            }
        }
        return PageRequest.of(pageable.getPageNumber(), size, sort);
    }
}

