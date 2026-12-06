package com.abug.catalog.application.port.out;

import com.abug.catalog.domain.model.ProductCategoryLink;
import com.abug.catalog.domain.valueobject.CategoryId;
import com.abug.catalog.domain.valueobject.ProductId;
import java.util.List;

public interface ProductCategoryStore {
    boolean exists(ProductId productId, CategoryId categoryId);
    List<ProductCategoryLink> findByProductId(ProductId productId);
    List<ProductCategoryLink> findByCategoryId(CategoryId categoryId);
    void add(ProductId productId, CategoryId categoryId);
    void remove(ProductId productId, CategoryId categoryId);
}
