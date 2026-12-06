package com.abug.catalog.infrastructure.web.controller;

import com.abug.catalog.application.command.CategoryCommand;
import com.abug.catalog.application.port.in.CategoryUseCase;
import com.abug.catalog.application.port.in.StorefrontCatalogQueryUseCase;
import com.abug.catalog.common.response.ApiResponse;
import com.abug.catalog.domain.valueobject.CategoryId;
import com.abug.catalog.domain.valueobject.ProductId;
import com.abug.catalog.infrastructure.web.dto.CategoryRequest;
import com.abug.catalog.infrastructure.web.dto.CategoryResponse;
import com.abug.catalog.infrastructure.web.dto.ProductResponse;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/categories")
@RequiredArgsConstructor
public class CategoryController {
    private final CategoryUseCase categories;
    private final StorefrontCatalogQueryUseCase queries;

    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping
    public ApiResponse<CategoryResponse> create(@Valid @RequestBody CategoryRequest request) {
        return ApiResponse.success(CategoryResponse.from(categories.create(command(request))));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PutMapping("/{id}")
    public ApiResponse<CategoryResponse> update(@PathVariable UUID id,
                                                @Valid @RequestBody CategoryRequest request) {
        return ApiResponse.success(CategoryResponse.from(categories.update(CategoryId.of(id), command(request))));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PatchMapping("/{id}/move")
    public ApiResponse<CategoryResponse> move(@PathVariable UUID id,
                                              @RequestParam(required = false) UUID parentId) {
        CategoryId targetParent = parentId == null ? null : CategoryId.of(parentId);
        return ApiResponse.success(CategoryResponse.from(categories.move(CategoryId.of(id), targetParent)));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping("/{id}/activate")
    public ApiResponse<CategoryResponse> activate(@PathVariable UUID id) {
        return ApiResponse.success(CategoryResponse.from(categories.setActive(CategoryId.of(id), true)));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping("/{id}/deactivate")
    public ApiResponse<CategoryResponse> deactivate(@PathVariable UUID id) {
        return ApiResponse.success(CategoryResponse.from(categories.setActive(CategoryId.of(id), false)));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable UUID id) {
        categories.delete(CategoryId.of(id));
        return ApiResponse.success(null);
    }

    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping("/admin/tree")
    public ApiResponse<List<CategoryResponse>> adminTree() {
        List<CategoryResponse> all = categories.tree().stream().map(CategoryResponse::from).toList();
        return ApiResponse.success(buildTree(null, all));
    }

    @GetMapping("/tree")
    public ApiResponse<List<CategoryResponse>> tree() {
        List<CategoryResponse> active = queries.categories().stream().map(CategoryResponse::from).toList();
        return ApiResponse.success(buildTree(null, active));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping("/{categoryId}/products/{productId}")
    public ApiResponse<Void> assign(@PathVariable UUID categoryId, @PathVariable UUID productId) {
        categories.assign(CategoryId.of(categoryId), ProductId.of(productId));
        return ApiResponse.success(null);
    }

    @PreAuthorize("hasRole('ADMIN')")
    @DeleteMapping("/{categoryId}/products/{productId}")
    public ApiResponse<Void> remove(@PathVariable UUID categoryId, @PathVariable UUID productId) {
        categories.remove(CategoryId.of(categoryId), ProductId.of(productId));
        return ApiResponse.success(null);
    }

    @GetMapping("/{categoryId}/products")
    public ApiResponse<Page<ProductResponse>> products(@PathVariable UUID categoryId, Pageable pageable) {
        return ApiResponse.success(
                queries.productsInCategory(CategoryId.of(categoryId), PageableSupport.productPageable(pageable))
                        .map(ProductResponse::from));
    }

    private List<CategoryResponse> buildTree(UUID parentId, List<CategoryResponse> categories) {
        return categories.stream()
                .filter(category -> Objects.equals(category.parentId(), parentId))
                .map(category -> new CategoryResponse(category.id(), category.name(), category.handle(),
                        category.description(), category.parentId(), category.active(),
                        buildTree(category.id(), categories)))
                .toList();
    }

    private static CategoryCommand command(CategoryRequest request) {
        return new CategoryCommand(request.name(), request.handle(), request.description(), request.parentId());
    }
}
