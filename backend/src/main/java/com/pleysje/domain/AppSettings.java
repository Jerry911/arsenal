package com.pleysje.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import java.time.Instant;

/** Single-row table with instance wide settings. */
@Entity
public class AppSettings {

    public static final long SINGLETON_ID = 1L;

    @Id
    public Long id = SINGLETON_ID;

    public boolean rangeMode;
    public boolean registrationOpen = true;
    public String rangeName;
    public String rangeAddress;
    public String rangeEmail;
    public String rangePhone;
    public String privacyContact;
    /** Check-in records older than this are deleted automatically (GDPR storage limitation). */
    public int dataRetentionMonths = 60;
    public boolean noticeboardEnabled = true;
    public Instant updatedAt;

    @PrePersist
    @PreUpdate
    void touch() {
        updatedAt = Instant.now();
    }
}
