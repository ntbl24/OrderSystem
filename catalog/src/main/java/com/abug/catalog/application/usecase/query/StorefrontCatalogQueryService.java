package com.abug.catalog.application.usecase.query;

import com.abug.catalog.application.port.in.ProductDetail;
import com.abug.catalog.application.port.in.StorefrontCatalogQueryUseCase;
import com.abug.catalog.application.port.out.CategoryStore;
import com.abug.catalog.application.port.out.OptionStore;
import com.abug.catalog.application.port.out.ProductCategoryStore;
import com.abug.catalog.application.port.out.ProductMediaStore;
import com.abug.catalog.application.port.out.ProductStore;
import com.abug.catalog.application.port.out.VariantStore;
import com.abug.catalog.domain.model.Category;
import com.abug.catalog.domain.model.ProductCategoryLink;
import com.abug.catalog.domain.exception.ResourceNotFoundException;
import com.abug.catalog.domain.model.Product;
import com.abug.catalog.domain.valueobject.CategoryId;
import com.abug.catalog.domain.valueobject.Handle;
import com.abug.catalog.domain.model.Variant;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class StorefrontCatalogQueryService implements StorefrontCatalogQueryUseCase {
    private final ProductStore products;
    private final CategoryStore categories;
    private final ProductCategoryStore productCategories;
    private final VariantStore variants;
    private final OptionStore options;
    private final ProductMediaStore media;

    @Override
    public Product productByHandle(Handle handle) {
        return products.findPublishedByHandle(handle)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found"));
    }

    @Override
    public ProductDetail detailByHandle(Handle handle) {
        Product product = productByHandle(handle);
        List<CategoryId> assignedCategoryIds = productCategories.findByProductId(product.getId()).stream()
                .map(ProductCategoryLink::categoryId)
                .toList();
        List<CategoryId> activeCategoryIds = categories.findAllById(assignedCategoryIds).stream()
                .filter(Category::isActive)
                .map(Category::getId)
                .toList();
        List<Variant> activeVariants = variants.findByProductId(product.getId()).stream()
                .filter(Variant::isActive)
                .toList();
        return new ProductDetail(
                product,
                activeCategoryIds,
                activeVariants,
                options.findByProductId(product.getId()),
                media.findByProductId(product.getId())
        );
    }

    @Override
    public Page<Product> browse(String query, CategoryId categoryId, Pageable pageable) {
        if (categoryId != null) {
            Category category = categories.findById(categoryId)
                    .orElseThrow(() -> new ResourceNotFoundException("Category not found"));
            if (!category.isActive()) {
                return Page.empty(pageable);
            }
        }
        return products.searchPublished(query == null ? null : query.trim(), categoryId, pageable);
    }

    @Override
    public Page<Product> productsInCategory(CategoryId categoryId, Pageable pageable) {
        Category category = categories.findById(categoryId)
                .orElseThrow(() -> new ResourceNotFoundException("Category not found"));
        if (!category.isActive()) {
            return Page.empty(pageable);
        }
        return products.findPublishedByCategory(categoryId, pageable);
    }

    @Override
    public List<Category> categories() {
        return categories.findAll().stream().filter(Category::isActive).toList();
    }
}
