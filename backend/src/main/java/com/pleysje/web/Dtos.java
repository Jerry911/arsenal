package com.pleysje.web;

import com.pleysje.domain.Enums.ActionType;
import com.pleysje.domain.Enums.Classification;
import com.pleysje.domain.Enums.LegalBasis;
import com.pleysje.domain.Enums.LicenceType;
import com.pleysje.domain.Enums.WeaponCategory;
import com.pleysje.domain.Enums.WeaponStatus;
import com.pleysje.domain.Licence;
import com.pleysje.domain.Province;
import com.pleysje.domain.User;
import com.pleysje.domain.Weapon;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/** Request and response bodies of the REST API. Entities are never serialised directly. */
public final class Dtos {

    private Dtos() {
    }

    public record LoginRequest(@NotBlank String email, @NotBlank String password) {
    }

    public record RegisterRequest(
            @NotBlank @Email @Size(max = 255) String email,
            @NotBlank @Size(min = 10, max = 128) String password,
            @NotBlank @Size(max = 100) String firstName,
            @NotBlank @Size(max = 100) String lastName,
            String language,
            boolean acceptPrivacy,
            boolean acceptRangeSharing) {
    }

    public record PasswordChange(@NotBlank String currentPassword, @NotBlank @Size(min = 10, max = 128) String newPassword) {
    }

    public record PasswordConfirm(@NotBlank String password) {
    }

    public record SessionUser(Long id, String email, String firstName, String lastName, String role, String language,
                              boolean privacyAccepted, boolean rangeSharingAccepted) {
        public static SessionUser of(User u) {
            return new SessionUser(u.id, u.email, u.firstName, u.lastName, u.role.name(), u.language,
                    u.privacyAcceptedAt != null, u.rangeSharingAcceptedAt != null);
        }
    }

    public record Profile(
            Long id,
            @NotBlank @Email @Size(max = 255) String email,
            String role,
            @NotBlank @Size(max = 100) String firstName,
            @NotBlank @Size(max = 100) String lastName,
            LocalDate birthDate,
            @Size(max = 150) String birthPlace,
            @Size(max = 20) String nationalNumber,
            @Size(max = 100) String nationality,
            @Size(max = 150) String profession,
            @Size(max = 50) String phone,
            @Size(max = 50) String mobile,
            @Size(max = 200) String street,
            @Size(max = 20) String houseNumber,
            @Size(max = 20) String box,
            @Size(max = 10) String postalCode,
            @Size(max = 100) String city,
            @Size(max = 100) String country,
            Province province,
            String language,
            boolean reminderEmails,
            boolean rangeEmails,
            Instant privacyAcceptedAt,
            Instant rangeSharingAcceptedAt,
            Instant createdAt) {

        public static Profile of(User u) {
            return new Profile(u.id, u.email, u.role.name(), u.firstName, u.lastName, u.birthDate, u.birthPlace,
                    u.nationalNumber, u.nationality, u.profession, u.phone, u.mobile, u.street, u.houseNumber, u.box,
                    u.postalCode, u.city, u.country, u.province, u.language, u.reminderEmails, u.rangeEmails,
                    u.privacyAcceptedAt, u.rangeSharingAcceptedAt, u.createdAt);
        }
    }

    public record WeaponDto(
            Long id,
            @NotNull WeaponCategory category,
            ActionType actionType,
            @NotBlank @Size(max = 100) String make,
            @Size(max = 100) String model,
            @Size(max = 50) String calibre,
            @Size(max = 100) String serialNumber,
            @Min(0) @Max(1000) Integer capacity,
            @Min(0) @Max(5000) Integer barrelLengthMm,
            @Min(0) @Max(5000) Integer totalLengthMm,
            WeaponStatus status,
            LegalBasis legalBasis,
            LocalDate acquiredOn,
            @Size(max = 200) String acquiredFrom,
            LocalDate disposedOn,
            @Size(max = 200) String disposedTo,
            @Size(max = 5000) String notes,
            Classification classification,
            boolean foldingStock,
            boolean converted,
            @Size(max = 300) String conversionDetails,
            BigDecimal purchasePrice,
            @Size(max = 200) String purchaseDocument,
            BigDecimal salePrice,
            @Size(max = 200) String saleDocument,
            Long photoId) {

        public static WeaponDto of(Weapon w) {
            return of(w, null);
        }

        public static WeaponDto of(Weapon w, Long photoId) {
            return new WeaponDto(w.id, w.category, w.actionType, w.make, w.model, w.calibre, w.serialNumber,
                    w.capacity, w.barrelLengthMm, w.totalLengthMm, w.status, w.legalBasis, w.acquiredOn,
                    w.acquiredFrom, w.disposedOn, w.disposedTo, w.notes, w.classification, w.foldingStock, w.converted,
                    w.conversionDetails, w.purchasePrice, w.purchaseDocument, w.salePrice, w.saleDocument, photoId);
        }

        public void applyTo(Weapon w) {
            w.category = category;
            w.actionType = actionType;
            w.make = make.trim();
            w.model = model;
            w.calibre = calibre;
            w.serialNumber = serialNumber;
            w.capacity = capacity;
            w.barrelLengthMm = barrelLengthMm;
            w.totalLengthMm = totalLengthMm;
            w.status = status == null ? WeaponStatus.OWNED : status;
            w.legalBasis = legalBasis;
            w.acquiredOn = acquiredOn;
            w.acquiredFrom = acquiredFrom;
            w.disposedOn = disposedOn;
            w.disposedTo = disposedTo;
            w.notes = notes;
            w.classification = classification;
            w.foldingStock = foldingStock;
            w.converted = converted;
            w.conversionDetails = conversionDetails;
            w.purchasePrice = purchasePrice;
            w.purchaseDocument = purchaseDocument;
            w.salePrice = salePrice;
            w.saleDocument = saleDocument;
        }
    }

    public record LicenceDto(
            Long id,
            @NotNull LicenceType type,
            @Size(max = 100) String number,
            @Size(max = 200) String issuingAuthority,
            LocalDate issuedOn,
            LocalDate expiresOn,
            Long weaponId,
            @Size(max = 5000) String notes,
            String state,
            Long daysLeft,
            @Size(max = 20) String categories) {

        public static LicenceDto of(Licence l) {
            LocalDate today = LocalDate.now();
            Long days = l.expiresOn == null ? null : ChronoUnit.DAYS.between(today, l.expiresOn);
            String state;
            if (days == null) {
                state = "VALID";
            } else if (days < 0) {
                state = "EXPIRED";
            } else if (days <= 90) {
                state = "EXPIRING";
            } else {
                state = "VALID";
            }
            return new LicenceDto(l.id, l.type, l.number, l.issuingAuthority, l.issuedOn, l.expiresOn, l.weaponId,
                    l.notes, state, days, l.categories);
        }

        public void applyTo(Licence l) {
            if (!java.util.Objects.equals(l.expiresOn, expiresOn)) {
                l.lastReminderDays = null; // renewed: reminders start again
            }
            l.type = type;
            l.number = number;
            l.issuingAuthority = issuingAuthority;
            l.issuedOn = issuedOn;
            l.expiresOn = expiresOn;
            l.weaponId = weaponId;
            l.notes = notes;
            l.categories = categories == null ? null
                    : categories.toUpperCase().replaceAll("[^A-E]", "").chars().distinct().sorted()
                    .mapToObj(c -> String.valueOf((char) c)).reduce((a, b) -> a + "," + b).orElse(null);
        }
    }
}
