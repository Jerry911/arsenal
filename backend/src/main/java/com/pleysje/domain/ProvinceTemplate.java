package com.pleysje.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import java.time.Instant;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** An official (fillable) PDF for a province and form type, uploaded by an administrator, with its field mapping. */
@Entity
@jakarta.persistence.Table(name = "form_template")
public class ProvinceTemplate {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @Enumerated(EnumType.STRING)
    public Province province;

    @Enumerated(EnumType.STRING)
    public com.pleysje.domain.Enums.FormType formType = com.pleysje.domain.Enums.FormType.MODEL4;

    public String fileName;

    @JdbcTypeCode(SqlTypes.VARBINARY)
    public byte[] pdf;

    /** JSON object: PDF field name -&gt; data key (see Model4Data). */
    public String mappingJson = "{}";

    /** Postal address of the weapons service, printed on the built-in layout. */
    public String authorityAddress;

    /** Weapons that fit on one copy of the form; more weapons repeat {@link #weaponPages}. Null: no limit. */
    public Integer weaponsPerForm;

    /** Pages repeated for every extra group of weapons, e.g. "2" or "4-9". Null: the whole form. */
    public String weaponPages;

    /** Version of the bundled official form this template comes from; null when uploaded by an administrator. */
    public String bundledVersion;

    /** True once an administrator changed the mapping or the PDF; bundled updates then leave it alone. */
    public boolean customised;

    public Instant uploadedAt;
    public Instant updatedAt;

    @PrePersist
    void prePersist() {
        uploadedAt = Instant.now();
        updatedAt = uploadedAt;
    }

    @PreUpdate
    void preUpdate() {
        updatedAt = Instant.now();
    }
}
