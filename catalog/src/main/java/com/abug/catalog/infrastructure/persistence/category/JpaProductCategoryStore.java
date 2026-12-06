package com.abug.catalog.infrastructure.persistence.category;

import com.abug.catalog.application.port.out.ProductCategoryStore;
import com.abug.catalog.domain.model.ProductCategoryLink;
import com.abug.catalog.domain.valueobject.CategoryId;
import com.abug.catalog.domain.valueobject.ProductId;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
@RequiredArgsConstructor
@Transactional
class JpaProductCategoryStore implements ProductCategoryStore {
    private final ProductCategoryRepository repository;

    @Override
    @Transactional(readOnly = true)
    public boolean exists(ProductId productId, CategoryId categoryId) {
        return repository.existsByProductIdAndCategoryId(productId.value(), categoryId.value());
    }

    @Override
    @Transactional(readOnly = true)
    public List<ProductCategoryLink> findByProductId(ProductId productId) {
        return repository.findByProductId(productId.value()).stream()
                .map(link -> new ProductCategoryLink(
                        ProductId.of(link.getProductId()),
                        CategoryId.of(link.getCategoryId())))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<ProductCategoryLink> findByCategoryId(CategoryId categoryId) {
        return repository.findByCategoryId(categoryId.value()).stream()
                .map(link -> new ProductCategoryLink(
                        ProductId.of(link.getProductId()),
                        CategoryId.of(link.getCategoryId())))
                .toList();
    }

    @Override
    public void add(ProductId productId, CategoryId categoryId) {
        repository.save(new ProductCategoryEntity(productId.value(), categoryId.value()));
    }

    @Override
    public void remove(ProductId productId, CategoryId categoryId) {
        repository.deleteByProductIdAndCategoryId(productId.value(), categoryId.value());
    }
}
