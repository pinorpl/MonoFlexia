package com.monoflexia.dynamic.domain;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.UUID;

@Entity
@Table(name = "attribute_definition", schema = "dynamic_model")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AttributeDefinition {

    public enum DataType {
        STRING, NUMBER, BOOLEAN, DATE
    }

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(columnDefinition = "uuid")
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "entity_id", nullable = false)
    private EntityDefinition entityDefinition;

    @Column(name = "attribute_name", nullable = false, length = 100)
    private String attributeName;

    @Enumerated(EnumType.STRING)
    @Column(name = "data_type", nullable = false, length = 20)
    private DataType dataType;

    @Column(name = "required", nullable = false)
    @Builder.Default
    private boolean required = false;
}
