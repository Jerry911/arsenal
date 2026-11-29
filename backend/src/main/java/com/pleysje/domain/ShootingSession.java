package com.pleysje.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import java.time.Instant;
import java.time.LocalDate;

/** An entry in the shooting log (sportschuttersboekje). */
@Entity
public class ShootingSession {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    public Long ownerId;
    public LocalDate sessionDate;
    /** Weapon category A-E of the sport shooter licence. */
    public String category;
    public String club;
    public Long weaponId;
    public Long ammoId;
    public Integer rounds;
    /** Name of the club official who signed (registered) the session. */
    public String signedBy;
    public Long checkInId;
    public String notes;
    public Instant createdAt;

    @PrePersist
    void prePersist() {
        createdAt = Instant.now();
    }
}
