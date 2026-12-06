package com.abug.catalog.infrastructure.persistence.category;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CategoryRepository extends JpaRepository<CategoryEntity, UUID> {
    Optional<CategoryEntity> findByHandle(String handle);
    boolean existsByHandle(String handle);
    List<CategoryEntity> findByParentId(UUID parentId);
    List<CategoryEntity> findAllByOrderByNameAsc();
}
