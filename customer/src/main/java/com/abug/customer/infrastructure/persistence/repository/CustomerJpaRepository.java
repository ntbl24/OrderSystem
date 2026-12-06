package com.abug.customer.infrastructure.persistence.repository;

import com.abug.customer.infrastructure.persistence.entity.CustomerEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface CustomerJpaRepository extends JpaRepository<CustomerEntity, UUID> {
    Optional<CustomerEntity> findByUserId(UUID userId);

    boolean existsByUserId(UUID userId);

    @Query("""
            select p from CustomerEntity p
            where lower(p.username) like lower(concat('%', :query, '%'))
               or lower(coalesce(p.firstName, '')) like lower(concat('%', :query, '%'))
               or lower(coalesce(p.lastName, '')) like lower(concat('%', :query, '%'))
            """)
    Page<CustomerEntity> search(@Param("query") String query, Pageable pageable);
}
