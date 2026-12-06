package com.abug.catalog.application.usecase.product;

import com.abug.catalog.application.command.ProductCommand;
import com.abug.catalog.application.port.in.ProductDetail;
import com.abug.catalog.application.port.in.ProductUseCase;
import com.abug.catalog.application.port.out.CatalogEventPort;
import com.abug.catalog.application.port.out.OptionStore;
import com.abug.catalog.application.port.out.ProductCategoryStore;
import com.abug.catalog.application.port.out.ProductMediaStore;
import com.abug.catalog.application.port.out.ProductStore;
import com.abug.catalog.application.port.out.VariantStore;
import com.abug.catalog.domain.ProductStatus;
import com.abug.catalog.domain.model.ProductCategoryLink;
import com.abug.catalog.domain.exception.BusinessRuleViolationException;
import com.abug.catalog.domain.exception.ConflictException;
import com.abug.catalog.domain.exception.ResourceNotFoundException;
import com.abug.catalog.domain.model.Product;
import com.abug.catalog.domain.valueobject.CategoryId;
import com.abug.catalog.domain.valueobject.Handle;
import com.abug.catalog.domain.valueobject.ProductId;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
public class ProductManagementService implements ProductUseCase {
    private final ProductStore products;
    private final VariantStore variants;
    private final OptionStore options;
    private final ProductMediaStore media;
    private final ProductCategoryStore productCategories;
    private final CatalogEventPort events;

    @Override
    public Product create(ProductCommand command) {
        Handle handle = Handle.of(command.handle());
        if (products.existsByHandle(handle)) {
            throw new ConflictException("Product handle already exists");
        }
        Product saved = products.save(Product.create(command.title(), handle, command.subtitle(),
                command.description(), command.brand()));
        events.record("catalog.product.created.v1", saved.getId().value());
        return saved;
    }

    @Override
    public Product update(ProductId id, ProductCommand command) {
        Product product = lock(id);
        Handle handle = Handle.of(command.handle());
        if (!product.getHandle().equals(handle) && products.existsByHandle(handle)) {
            throw new ConflictException("Product handle already exists");
        }
        product.updateDetails(command.title(), handle, command.subtitle(), command.description(),
                command.brand());
        Product saved = products.save(product);
        events.record("catalog.product.updated.v1", saved.getId().value());
        return saved;
    }

    @Override
    @Transactional(readOnly = true)
    public Product get(ProductId id) {
        return products.findById(id).orElseThrow(() -> new ResourceNotFoundException("Product not found"));
    }

    @Override
    @Transactional(readOnly = true)
    public ProductDetail getAdminDetail(ProductId id) {
        Product product = get(id);
        List<CategoryId> categoryIds = productCategories.findByProductId(id).stream()
                .map(ProductCategoryLink::categoryId)
                .toList();
        return new ProductDetail(
                product,
                categoryIds,
                variants.findByProductId(id),
                options.findByProductId(id),
                media.findByProductId(id)
        );
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Product> list(ProductStatus status, Pageable pageable) {
        return products.list(status, pageable);
    }

    @Override
    public void publish(ProductId id) {
        Product product = lock(id);
        if (variants.countActiveByProductId(id) == 0) {
            throw new BusinessRuleViolationException("Product must have an active variant before publishing");
        }
        product.publish(true);
        products.save(product);
        events.record("catalog.product.published.v1", id.value());
    }

    @Override
    public void unpublish(ProductId id) {
        Product product = lock(id);
        product.unpublish();
        products.save(product);
        events.record("catalog.product.unpublished.v1", id.value());
    }

    @Override
    public void archive(ProductId id) {
        Product product = lock(id);
        product.archive();
        products.save(product);
        events.record("catalog.product.archived.v1", id.value());
    }

    @Override
    public void restore(ProductId id) {
        Product product = lock(id);
        product.restore();
        products.save(product);
        events.record("catalog.product.restored.v1", id.value());
    }

    private Product lock(ProductId id) {
        return products.lockById(id).orElseThrow(() -> new ResourceNotFoundException("Product not found"));
    }
}
