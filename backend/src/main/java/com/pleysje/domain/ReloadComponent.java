package com.pleysje.domain;

import com.pleysje.domain.Enums.ComponentType;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import java.math.BigDecimal;
import java.time.Instant;

/** Powder, primers, bullets or cases in stock. */
@Entity
public class ReloadComponent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    public Long ownerId;

    @Enumerated(EnumType.STRING)
    public ComponentType type;

    public String brand;
    public String name;
    public String calibre;
    public BigDecimal quantity = BigDecimal.ZERO;
    /** pcs, g, gr (grains), kg, lb */
    public String unit;
    public String lot;
    public String storageLocation;
    public String notes;
    public Instant createdAt;
    public Instant updatedAt;

    @PrePersist
    void prePersist() {
        createdAt = Instant.now();
        updatedAt = createdAt;
    }

    @PreUpdate
    void preUpdate() {
        updatedAt = Instant.now();
    }
}
