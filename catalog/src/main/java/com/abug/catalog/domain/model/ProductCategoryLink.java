package com.abug.catalog.domain.model;

import com.abug.catalog.domain.valueobject.CategoryId;
import com.abug.catalog.domain.valueobject.ProductId;

public record ProductCategoryLink(ProductId productId, CategoryId categoryId) {}
