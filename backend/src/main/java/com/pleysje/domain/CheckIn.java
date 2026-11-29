package com.pleysje.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import java.time.Instant;

/** A visit to the range (range mode only). */
@Entity
public class CheckIn {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    public Long userId;
    public Instant checkedInAt;
    public Instant checkedOutAt;
    public String lane;
    /** Snapshot of the licence shown at check-in, e.g. "Sportschutterslicentie 12345 (tot 2027-03-01)". */
    public String licenceSummary;
    public Long registeredById;
    public String notes;
}
