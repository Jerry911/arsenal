package com.pleysje.domain;

import com.pleysje.domain.Enums.ActionType;
import com.pleysje.domain.Enums.LegalBasis;
import com.pleysje.domain.Enums.WeaponCategory;
import com.pleysje.domain.Enums.WeaponStatus;
import com.pleysje.security.EncryptedStringConverter;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import java.time.Instant;
import java.time.LocalDate;

@Entity
public class Weapon {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    public Long ownerId;

    @Enumerated(EnumType.STRING)
    public WeaponCategory category;

    @Enumerated(EnumType.STRING)
    public ActionType actionType;

    public String make;
    public String model;
    public String calibre;

    @Convert(converter = EncryptedStringConverter.class)
    @Column(name = "serial_number_enc")
    public String serialNumber;

    public Integer capacity;
    public Integer barrelLengthMm;
    public Integer totalLengthMm;

    @Enumerated(EnumType.STRING)
    public WeaponStatus status = WeaponStatus.OWNED;

    @Enumerated(EnumType.STRING)
    public LegalBasis legalBasis;

    public LocalDate acquiredOn;
    public String acquiredFrom;
    public LocalDate disposedOn;
    public String disposedTo;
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

    public String makeModel() {
        return (make + (model == null || model.isBlank() ? "" : " " + model)).trim();
    }
}
