package com.pleysje.pdf;

import com.pleysje.domain.Enums.ActionType;
import com.pleysje.domain.Enums.Model4Reason;
import com.pleysje.domain.Enums.WeaponCategory;
import com.pleysje.domain.Province;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;

/** Everything asked in the Model 4 wizard that is not part of the user's profile. */
public record Model4Payload(
        @NotNull Province province,
        String language,
        @NotNull Model4Reason reason,
        @Size(max = 2000) String reasonDetails,
        @NotEmpty @Size(max = 10) @Valid List<WeaponItem> weapons,
        @Valid Seller seller,
        @Size(max = 100) String sportLicenceNumber,
        LocalDate sportLicenceExpiry,
        @Size(max = 200) String clubName,
        @Size(max = 100) String huntingPermitNumber,
        @Size(max = 100) String place,
        LocalDate date,
        List<String> attachments,
        @Size(max = 2000) String remarks,
        boolean builtInLayout,
        List<Long> cohabitantIds,
        boolean signApplicant) {

    /** The same request with other weapons (used to fill one copy of a form per group of weapons). */
    public Model4Payload withWeapons(List<WeaponItem> items) {
        return new Model4Payload(province, language, reason, reasonDetails, items, seller, sportLicenceNumber,
                sportLicenceExpiry, clubName, huntingPermitNumber, place, date, attachments, remarks, builtInLayout,
                cohabitantIds, signApplicant);
    }

    public record WeaponItem(
            Long weaponId,
            @NotNull WeaponCategory category,
            ActionType actionType,
            @NotNull @Size(min = 1, max = 100) String make,
            @Size(max = 100) String model,
            @Size(max = 50) String calibre,
            @Size(max = 100) String serialNumber,
            Integer capacity,
            Integer barrelLengthMm,
            Integer totalLengthMm,
            boolean saveToInventory) {
    }

    /** type: DEALER, PRIVATE, INHERITANCE, OTHER */
    public record Seller(
            String type,
            @Size(max = 200) String name,
            @Size(max = 100) String approvalNumber,
            @Size(max = 300) String address) {
    }

    public static final List<String> ATTACHMENTS = List.of(
            "ID_COPY", "MEDICAL_CERTIFICATE", "SPORT_LICENCE_COPY", "CLUB_MEMBERSHIP", "THEORY_PRACTICAL_EXAM",
            "COHABITANT_CONSENT", "HUNTING_PERMIT_COPY", "PURCHASE_DOCUMENT", "PREVIOUS_LICENCE");
}
