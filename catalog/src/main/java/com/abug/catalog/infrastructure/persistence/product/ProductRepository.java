package com.abug.catalog.infrastructure.persistence.product;

import com.abug.catalog.domain.ProductStatus;
import com.abug.catalog.infrastructure.persistence.category.CategoryEntity;
import com.abug.catalog.infrastructure.persistence.category.ProductCategoryEntity;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProductRepository extends JpaRepository<ProductEntity, UUID> {
    Optional<ProductEntity> findByHandle(String handle);
    Optional<ProductEntity> findByHandleAndStatus(String handle, ProductStatus status);
    boolean existsByHandle(String handle);
    Page<ProductEntity> findByStatus(ProductStatus status, Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from ProductEntity p where p.id = :id")
    Optional<ProductEntity> lockById(@Param("id") UUID id);

    @Query(value = """
            select p from ProductEntity p
            where p.status = com.abug.catalog.domain.ProductStatus.PUBLISHED
              and (:query is null or :query = ''
                   or lower(p.title) like lower(concat('%', :query, '%'))
                   or lower(p.description) like lower(concat('%', :query, '%')))
              and (:categoryId is null or exists (
                   select pc.id from ProductCategoryEntity pc
                   join CategoryEntity c on c.id = pc.categoryId
                   where pc.productId = p.id and pc.categoryId = :categoryId and c.active = true))
            """,
            countQuery = """
            select count(p) from ProductEntity p
            where p.status = com.abug.catalog.domain.ProductStatus.PUBLISHED
              and (:query is null or :query = ''
                   or lower(p.title) like lower(concat('%', :query, '%'))
                   or lower(p.description) like lower(concat('%', :query, '%')))
              and (:categoryId is null or exists (
                   select pc.id from ProductCategoryEntity pc
                   join CategoryEntity c on c.id = pc.categoryId
                   where pc.productId = p.id and pc.categoryId = :categoryId and c.active = true))
            """)
    Page<ProductEntity> searchPublished(@Param("query") String query,
                                        @Param("categoryId") UUID categoryId,
                                        Pageable pageable);

    @Query(value = """
            select p from ProductEntity p
            where p.status = com.abug.catalog.domain.ProductStatus.PUBLISHED
              and exists (
                   select pc.id from ProductCategoryEntity pc
                   join CategoryEntity c on c.id = pc.categoryId
                   where pc.productId = p.id and pc.categoryId = :categoryId and c.active = true)
            """,
            countQuery = """
            select count(p) from ProductEntity p
            where p.status = com.abug.catalog.domain.ProductStatus.PUBLISHED
              and exists (
                   select pc.id from ProductCategoryEntity pc
                   join CategoryEntity c on c.id = pc.categoryId
                   where pc.productId = p.id and pc.categoryId = :categoryId and c.active = true)
            """)
    Page<ProductEntity> findPublishedByCategory(@Param("categoryId") UUID categoryId, Pageable pageable);
}
