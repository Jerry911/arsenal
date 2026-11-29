package com.pleysje.domain;

import com.pleysje.domain.Enums.LicenceType;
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

/** A licence, permit or other dated document (wapenvergunning, sportschutterslicentie, ...). */
@Entity
public class Licence {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    public Long ownerId;

    @Enumerated(EnumType.STRING)
    public LicenceType type;

    /** Licence / permit number, encrypted at rest. */
    @jakarta.persistence.Convert(converter = com.pleysje.security.EncryptedStringConverter.class)
    public String number;
    public String issuingAuthority;
    /** Weapon categories of a sport shooter licence, e.g. "B,D". */
    public String categories;
    public LocalDate issuedOn;
    public LocalDate expiresOn;
    public Long weaponId;
    public String notes;
    public Integer lastReminderDays;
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

    public boolean isValidOn(LocalDate day) {
        return (issuedOn == null || !issuedOn.isAfter(day)) && (expiresOn == null || !expiresOn.isBefore(day));
    }
}
