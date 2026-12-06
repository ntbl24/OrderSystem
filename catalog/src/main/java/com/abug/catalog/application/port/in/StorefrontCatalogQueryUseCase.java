package com.abug.catalog.application.port.in;

import com.abug.catalog.domain.model.Category;
import com.abug.catalog.domain.model.Product;
import com.abug.catalog.domain.valueobject.CategoryId;
import com.abug.catalog.domain.valueobject.Handle;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface StorefrontCatalogQueryUseCase {
    Product productByHandle(Handle handle);
    ProductDetail detailByHandle(Handle handle);
    Page<Product> browse(String query, CategoryId categoryId, Pageable pageable);
    Page<Product> productsInCategory(CategoryId categoryId, Pageable pageable);
    List<Category> categories();
}

