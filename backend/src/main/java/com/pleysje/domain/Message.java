package com.pleysje.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import java.time.Instant;

/** A message between two users, usually about a listing. */
@Entity
public class Message {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    public Long listingId;
    /** Kept so the conversation still makes sense after the listing is deleted. */
    public String listingTitle;
    public Long senderId;
    public Long recipientId;
    public String body;
    public Instant createdAt;
    public Instant readAt;

    @PrePersist
    void prePersist() {
        createdAt = Instant.now();
    }
}
