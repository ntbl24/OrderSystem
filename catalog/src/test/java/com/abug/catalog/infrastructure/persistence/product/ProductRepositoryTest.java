package com.abug.catalog.infrastructure.persistence.product;

import com.abug.catalog.application.port.out.CategoryStore;
import com.abug.catalog.application.port.out.ProductCategoryStore;
import com.abug.catalog.application.port.out.ProductStore;
import com.abug.catalog.application.port.out.VariantStore;
import com.abug.catalog.domain.ProductStatus;
import com.abug.catalog.domain.model.Category;
import com.abug.catalog.domain.model.Product;
import com.abug.catalog.domain.valueobject.Handle;
import com.abug.catalog.domain.valueobject.Price;
import com.abug.catalog.domain.valueobject.Sku;
import com.abug.catalog.domain.model.Variant;
import java.math.BigDecimal;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Transactional
class ProductRepositoryTest {
    @Autowired private ProductStore products;
    @Autowired private CategoryStore categories;
    @Autowired private ProductCategoryStore productCategories;
    @Autowired private VariantStore variants;

    @Test
    void searchPublished_withCategoryAndPage_shouldFilterInDatabase() {
        Category category = categories.save(Category.create("Clothing", Handle.of("clothing"), null, null));
        Category otherCategory = categories.save(Category.create("Shoes", Handle.of("shoes"), null, null));
        Product assigned = published("Blue shirt", "blue-shirt");
        Product other = published("Red shirt", "red-shirt");
        Product draft = products.save(Product.create("Draft shirt", Handle.of("draft-shirt"), null, null, null));
        productCategories.add(assigned.getId(), category.getId());
        productCategories.add(other.getId(), otherCategory.getId());

        var result = products.searchPublished("shirt", category.getId(), PageRequest.of(0, 10));

        assertThat(result.getContent()).extracting(Product::getId).containsExactly(assigned.getId());
        assertThat(result.getTotalElements()).isEqualTo(1);
        assertThat(draft.getStatus()).isEqualTo(ProductStatus.DRAFT);
    }

    @Test
    void findPublishedByCategory_whenCategoryInactive_shouldReturnEmptyPage() {
        Category category = categories.save(Category.create("Clothing", Handle.of("clothing-inactive"), null, null));
        category.deactivate();
        categories.save(category);
        Product product = published("Blue shirt", "blue-shirt-inactive");
        productCategories.add(product.getId(), category.getId());

        var result = products.findPublishedByCategory(category.getId(), PageRequest.of(0, 10));

        assertThat(result.getContent()).isEmpty();
        assertThat(result.getTotalElements()).isZero();
    }

    private Product published(String title, String handle) {
        Product product = products.save(Product.create(title, Handle.of(handle), null, null, null));
        variants.save(Variant.create(product.getId(), Sku.of(handle + "-sku"), null, null,
                Price.of(BigDecimal.TEN), null, null, null, 0, Set.of(), List.of()));
        product.publish(true);
        return products.save(product);
    }
}
