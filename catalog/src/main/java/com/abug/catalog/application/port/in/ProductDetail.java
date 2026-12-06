package com.abug.catalog.application.port.in;

import com.abug.catalog.domain.model.ProductMedia;
import com.abug.catalog.domain.model.ProductOption;
import com.abug.catalog.domain.model.Product;
import com.abug.catalog.domain.valueobject.CategoryId;
import com.abug.catalog.domain.model.Variant;
import java.util.List;

public record ProductDetail(
        Product product,
        List<CategoryId> categoryIds,
        List<Variant> variants,
        List<ProductOption> options,
        List<ProductMedia> media
) {}

