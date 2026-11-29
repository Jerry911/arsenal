package com.pleysje.domain;

import com.pleysje.domain.Enums.AmmoKind;
import jakarta.persistence.Column;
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
import java.time.LocalDate;

/** Factory ammunition, or a batch of reloaded cartridges. */
@Entity
public class Ammo {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    public Long ownerId;

    @Enumerated(EnumType.STRING)
    public AmmoKind kind;

    public String calibre;
    public String brand;
    public String product;
    public String bulletType;
    public BigDecimal bulletWeightGr;
    public int quantity;
    public String lot;
    public String storageLocation;
    public LocalDate purchasedOn;
    public BigDecimal price;
    public Long recipeId;
    public String powder;
    public BigDecimal chargeGr;
    public String primer;
    @Column(name = "case_info")
    public String caseInfo;
    public BigDecimal oalMm;
    public LocalDate loadedOn;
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
