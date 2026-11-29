package com.pleysje.pdf;

import com.pleysje.domain.Province;
import com.pleysje.domain.User;
import java.time.LocalDate;
import java.util.List;

/** Fictitious applicant and requests, used to test form mappings (admin "test" button and the test suite). */
public final class SampleData {

    private SampleData() {
    }

    public static User user() {
        User u = new User();
        u.firstName = "Antonius";
        u.lastName = "Kuypers";
        u.birthDate = LocalDate.of(1985, 4, 12);
        u.birthPlace = "Gent";
        u.nationalNumber = "85.04.12-123.45";
        u.nationality = "Belg";
        u.profession = "Bediende";
        u.street = "Voorbeeldstraat";
        u.houseNumber = "12";
        u.box = "3";
        u.postalCode = "9000";
        u.city = "Gent";
        u.country = "België";
        u.phone = "09 123 45 67";
        u.mobile = "0470 12 34 56";
        u.email = "ton.kuypers@example.org";
        return u;
    }

    public static Model4Payload model4(Province p) {
        var w = new Model4Payload.WeaponItem(null, com.pleysje.domain.Enums.WeaponCategory.PISTOL,
                com.pleysje.domain.Enums.ActionType.SEMI_AUTOMATIC, "Glock", "17 Gen5", "9x19mm", "ABC123", 17, 114, 202, false);
        var w2 = new Model4Payload.WeaponItem(null, com.pleysje.domain.Enums.WeaponCategory.RIFLE,
                com.pleysje.domain.Enums.ActionType.BOLT_ACTION, "Tikka", "T3x TAC A1", ".308 Win", "T3X998877", 10, 610, 1090, false);
        return new Model4Payload(p, null, com.pleysje.domain.Enums.Model4Reason.SPORT_SHOOTING, "Sportschieten ISSF/IPSC",
                List.of(w, w2), new Model4Payload.Seller("DEALER", "Wapenhandel Voorbeeld", "AH-12345", "Marktplein 1, 9000 Gent"),
                "SSL-123456", LocalDate.now().plusYears(2), "Schietclub Voorbeeld", null, "Gent", LocalDate.now(),
                List.of("ID_COPY", "MEDICAL_CERTIFICATE", "SPORT_LICENCE_COPY"), "Testaanvraag", false, List.of(), false);
    }

    public static List<com.pleysje.domain.Weapon> inventory() {
        var a = new com.pleysje.domain.Weapon();
        a.category = com.pleysje.domain.Enums.WeaponCategory.REVOLVER;
        a.actionType = com.pleysje.domain.Enums.ActionType.REVOLVER;
        a.make = "Smith & Wesson";
        a.model = "686";
        a.calibre = ".357 Magnum";
        a.serialNumber = "SW686123";
        a.barrelLengthMm = 152;
        a.totalLengthMm = 305;
        a.legalBasis = com.pleysje.domain.Enums.LegalBasis.MODEL4;
        var b = new com.pleysje.domain.Weapon();
        b.category = com.pleysje.domain.Enums.WeaponCategory.SHOTGUN;
        b.actionType = com.pleysje.domain.Enums.ActionType.BREAK_ACTION;
        b.make = "Beretta";
        b.model = "686 Silver Pigeon";
        b.calibre = "12/76";
        b.serialNumber = "BER55544";
        b.barrelLengthMm = 710;
        b.totalLengthMm = 1150;
        b.legalBasis = com.pleysje.domain.Enums.LegalBasis.HUNTING_PERMIT;
        return List.of(a, b);
    }

    public static List<com.pleysje.domain.HouseholdMember> cohabitants() {
        var h = new com.pleysje.domain.HouseholdMember();
        h.firstName = "Maria";
        h.lastName = "Kuypers-Janssens";
        h.relationship = "echtgenote";
        h.birthDate = LocalDate.of(1987, 9, 21);
        h.birthPlace = "Brugge";
        return List.of(h);
    }

    public static Model9Payload model9(Province p) {
        return new Model9Payload(p, null, "TRANSFEROR", new Model9Payload.Party("Janssens", "Marie", LocalDate.of(1990, 2, 3),
                "Brugge", "90.02.03-123.45", "Kerkplein", "1", null, "8000", "Brugge"), "SPORT_SHOOTER_LICENCE", "SSL-654321",
                LocalDate.now().plusYears(1), "B,D", model4(p).weapons(), LocalDate.now(), "Gent", false, false);
    }

    public static EfpPayload efp(Province p) {
        return new EfpPayload(p, null, "MODIFY", "BE-EFP-0001", LocalDate.now().plusYears(3), model4(p).weapons(),
                java.util.List.of(), "Gent", LocalDate.now(), List.of("PHOTO", "ID_COPY", "LICENCE_COPIES"), null, false);
    }

}
