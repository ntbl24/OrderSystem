package com.abug.catalog.application.port.out;

import com.abug.catalog.domain.ProductStatus;
import com.abug.catalog.domain.model.Product;
import com.abug.catalog.domain.valueobject.CategoryId;
import com.abug.catalog.domain.valueobject.Handle;
import com.abug.catalog.domain.valueobject.ProductId;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface ProductStore {
    Optional<Product> findById(ProductId id);
    Optional<Product> lockById(ProductId id);
    Optional<Product> findPublishedByHandle(Handle handle);
    boolean existsById(ProductId id);
    boolean existsByHandle(Handle handle);
    Product save(Product product);
    Page<Product> list(ProductStatus status, Pageable pageable);
    Page<Product> searchPublished(String query, CategoryId categoryId, Pageable pageable);
    Page<Product> findPublishedByCategory(CategoryId categoryId, Pageable pageable);
}
