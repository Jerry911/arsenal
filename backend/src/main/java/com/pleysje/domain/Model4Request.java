package com.pleysje.domain;

import com.pleysje.domain.Enums.Model4Reason;
import com.pleysje.domain.Enums.Model4Status;
import com.pleysje.security.EncryptedStringConverter;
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

/** A Model 4 application prepared in the app. The weapon/seller details are kept as JSON. */
@Entity
public class Model4Request {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    public Long ownerId;

    @Enumerated(EnumType.STRING)
    public com.pleysje.domain.Enums.FormType formType = com.pleysje.domain.Enums.FormType.MODEL4;

    @Enumerated(EnumType.STRING)
    public Province province;

    @Enumerated(EnumType.STRING)
    public Model4Reason reason;

    /** Contains serial numbers, so it is encrypted at rest. */
    @Convert(converter = EncryptedStringConverter.class)
    public String payloadJson;

    @Enumerated(EnumType.STRING)
    public Model4Status status = Model4Status.DRAFT;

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
