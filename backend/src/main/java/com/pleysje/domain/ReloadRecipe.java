package com.pleysje.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import java.math.BigDecimal;
import java.time.Instant;

/** A personal load recipe (reloading list). */
@Entity
public class ReloadRecipe {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    public Long ownerId;
    public String name;
    public String calibre;
    public String bullet;
    public BigDecimal bulletWeightGr;
    public String powder;
    public BigDecimal chargeGr;
    public String primer;
    @Column(name = "case_info")
    public String caseInfo;
    public BigDecimal oalMm;
    public BigDecimal velocityMs;
    public Long weaponId;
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
