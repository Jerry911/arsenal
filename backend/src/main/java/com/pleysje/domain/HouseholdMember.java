package com.pleysje.domain;

import com.pleysje.security.EncryptedBytesConverter;
import com.pleysje.security.EncryptedStringConverter;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import java.time.Instant;
import java.time.LocalDate;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** A family member / cohabitant, e.g. for the cohabitant consent that goes with a Model 4. */
@Entity
public class HouseholdMember {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    public Long ownerId;
    public String firstName;
    public String lastName;
    public String relationship;
    public LocalDate birthDate;
    public String birthPlace;

    @Convert(converter = EncryptedStringConverter.class)
    @Column(name = "national_number_enc")
    public String nationalNumber;

    @Convert(converter = EncryptedBytesConverter.class)
    @Column(name = "signature_enc")
    @JdbcTypeCode(SqlTypes.VARBINARY)
    public byte[] signature;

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

    public String fullName() {
        return (firstName + " " + lastName).trim();
    }

    public boolean isAdult(LocalDate on) {
        return birthDate == null || !birthDate.plusYears(18).isAfter(on);
    }
}
