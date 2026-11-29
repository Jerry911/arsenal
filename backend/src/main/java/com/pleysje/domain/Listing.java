package com.pleysje.domain;

import com.pleysje.domain.Enums.ListingCategory;
import com.pleysje.domain.Enums.ListingStatus;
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

/** An item on the noticeboard (for sale). */
@Entity
public class Listing {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    public Long ownerId;
    public Long weaponId;

    @Enumerated(EnumType.STRING)
    public ListingCategory category;

    public String title;
    public String description;
    public String calibre;
    public BigDecimal price;
    public boolean permitRequired;
    public String location;

    @Enumerated(EnumType.STRING)
    public ListingStatus status = ListingStatus.ACTIVE;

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
