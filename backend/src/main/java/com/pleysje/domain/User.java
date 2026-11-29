package com.pleysje.domain;

import com.pleysje.domain.Enums.Role;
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
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "app_user")
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    public String email;
    public String passwordHash;

    @Enumerated(EnumType.STRING)
    public Role role = Role.USER;

    public boolean enabled = true;

    public String firstName;
    public String lastName;
    public LocalDate birthDate;
    public String birthPlace;

    /** Rijksregisternummer / numéro de registre national — encrypted at rest. */
    @Convert(converter = EncryptedStringConverter.class)
    @Column(name = "national_number_enc")
    public String nationalNumber;

    public String nationality;
    public String profession;
    public String phone;
    public String mobile;
    public String street;
    public String houseNumber;
    public String box;
    public String postalCode;
    public String city;
    public String country;

    @Enumerated(EnumType.STRING)
    public Province province;

    /** PNG of the user's signature, encrypted. */
    @Convert(converter = com.pleysje.security.EncryptedBytesConverter.class)
    @Column(name = "signature_enc")
    @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.VARBINARY)
    public byte[] signature;

    public String language = "nl";
    public boolean reminderEmails = true;
    public boolean rangeEmails = false;
    public Instant privacyAcceptedAt;
    public Instant rangeSharingAcceptedAt;
    public Instant createdAt;
    public Instant updatedAt;
    public Instant lastLoginAt;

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
}
