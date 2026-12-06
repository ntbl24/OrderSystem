package com.abug.catalog.infrastructure.persistence.option;

import jakarta.persistence.*;
import com.abug.catalog.domain.model.OptionValue;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "catalog_option_values")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class OptionValueEntity {
    @Id
    private UUID id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "option_id", nullable = false)
    private CatalogOptionEntity option;
    @Column(name = "\"value\"", nullable = false)
    private String value;
    @Column(name = "display_position", nullable = false)
    private int position;

    OptionValueEntity(CatalogOptionEntity option) {
        this.option = option;
    }

    void apply(OptionValue value) {
        this.id = value.id().value();
        this.value = value.value();
        this.position = value.position();
    }

    public UUID getId() { return id; }
    public CatalogOptionEntity getOption() { return option; }
    public String getValue() { return value; }
    public int getPosition() { return position; }
}
