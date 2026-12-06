package com.abug.catalog.application.port.in;

import com.abug.catalog.application.command.ProductCommand;
import com.abug.catalog.domain.ProductStatus;
import com.abug.catalog.domain.model.Product;
import com.abug.catalog.domain.valueobject.ProductId;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface ProductUseCase {
    Product create(ProductCommand command);
    Product update(ProductId id, ProductCommand command);
    Product get(ProductId id);
    ProductDetail getAdminDetail(ProductId id);
    Page<Product> list(ProductStatus status, Pageable pageable);
    void publish(ProductId id);
    void unpublish(ProductId id);
    void archive(ProductId id);
    void restore(ProductId id);
}

