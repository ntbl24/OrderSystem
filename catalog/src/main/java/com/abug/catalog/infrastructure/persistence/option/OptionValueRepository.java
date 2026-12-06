package com.abug.catalog.infrastructure.persistence.option;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OptionValueRepository extends JpaRepository<OptionValueEntity, UUID> {
    @Query("""
            select value from OptionValueEntity value
            join fetch value.option option
            left join fetch option.values
            where value.id = :id
            """)
    java.util.Optional<OptionValueEntity> findWithOptionById(@Param("id") UUID id);
}
