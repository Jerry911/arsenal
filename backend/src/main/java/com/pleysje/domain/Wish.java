package com.pleysje.domain;

import com.pleysje.domain.Enums.ListingCategory;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Arrays;
import java.util.Locale;

/** Something the user is looking for. New matching listings are flagged and optionally e-mailed. */
@Entity
public class Wish {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    public Long ownerId;

    @Enumerated(EnumType.STRING)
    public ListingCategory category;

    public String keywords;
    public String calibre;
    public BigDecimal maxPrice;
    public boolean notifyEmail = true;
    public Instant lastSeenAt;
    public Instant createdAt;

    @PrePersist
    void prePersist() {
        createdAt = Instant.now();
    }

    /** All keywords must appear in title or description; category, calibre and price must fit. */
    public boolean matches(Listing l) {
        if (l.status != com.pleysje.domain.Enums.ListingStatus.ACTIVE || l.ownerId.equals(ownerId)) {
            return false;
        }
        if (category != null && category != l.category) {
            return false;
        }
        if (calibre != null && !calibre.isBlank()
                && (l.calibre == null || !norm(l.calibre).contains(norm(calibre)))) {
            return false;
        }
        if (maxPrice != null && l.price != null && l.price.compareTo(maxPrice) > 0) {
            return false;
        }
        String text = norm(l.title + " " + (l.description == null ? "" : l.description) + " "
                + (l.calibre == null ? "" : l.calibre));
        return Arrays.stream(keywords.split("[\\s,]+")).filter(k -> !k.isBlank()).allMatch(k -> text.contains(norm(k)));
    }

    private static String norm(String s) {
        return s.toLowerCase(Locale.ROOT).replaceAll("[\\s.]", "");
    }
}
