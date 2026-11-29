package com.pleysje.domain;

import com.pleysje.domain.Enums.AttachmentKind;
import com.pleysje.security.EncryptedBytesConverter;
import jakarta.persistence.Basic;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import java.time.Instant;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** A photo, document or link attached to a weapon, licence or noticeboard listing. Content is encrypted. */
@Entity
public class Attachment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    public Long ownerId;
    public Long weaponId;
    public Long licenceId;
    public Long listingId;

    @Enumerated(EnumType.STRING)
    public AttachmentKind kind;

    public String title;
    public String fileName;
    public String contentType;
    public Long sizeBytes;

    @Convert(converter = EncryptedBytesConverter.class)
    @Column(name = "content_enc")
    @JdbcTypeCode(SqlTypes.VARBINARY)
    @Basic(fetch = FetchType.LAZY)
    public byte[] content;

    public String url;
    public int sortOrder;
    public Instant createdAt;

    @PrePersist
    void prePersist() {
        createdAt = Instant.now();
    }
}
