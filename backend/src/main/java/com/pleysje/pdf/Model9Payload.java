package com.pleysje.pdf;

import com.pleysje.domain.Province;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;

/** Model 9: transfer of a weapon to a hunter or sport shooter. The user is either the transferor or the acquirer. */
public record Model9Payload(
        @NotNull Province province,
        String language,
        /** TRANSFEROR (I give the weapon) or ACQUIRER (I receive it) */
        @NotNull String role,
        @NotNull @Valid Party otherParty,
        /** SPORT_SHOOTER_LICENCE, PROVISIONAL_SPORT_SHOOTER_LICENCE or HUNTING_PERMIT */
        String acquirerLicenceType,
        @Size(max = 100) String acquirerLicenceNumber,
        LocalDate acquirerLicenceExpiry,
        @Size(max = 20) String acquirerCategories,
        @NotEmpty @Size(max = 10) @Valid List<Model4Payload.WeaponItem> weapons,
        LocalDate transferDate,
        @Size(max = 100) String place,
        boolean updateInventory,
        boolean signApplicant) {

    public record Party(
            @Size(max = 100) String lastName,
            @Size(max = 100) String firstName,
            LocalDate birthDate,
            @Size(max = 150) String birthPlace,
            @Size(max = 20) String nationalNumber,
            @Size(max = 200) String street,
            @Size(max = 20) String houseNumber,
            @Size(max = 20) String box,
            @Size(max = 10) String postalCode,
            @Size(max = 100) String city) {
    }

    public boolean iAmTransferor() {
        return !"ACQUIRER".equals(role);
    }
}
