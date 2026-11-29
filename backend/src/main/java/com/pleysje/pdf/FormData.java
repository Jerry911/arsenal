package com.pleysje.pdf;

import com.pleysje.domain.User;
import com.pleysje.pdf.Model4Data.KeyInfo;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Data keys for the Model 9 and the European firearms pass (for mapping official PDFs). */
public final class FormData {

    private FormData() {
    }

    private static final String[][] PERSON = {
            {"lastName", "Naam"}, {"firstName", "Voornaam"}, {"fullName", "Naam en voornaam"},
            {"birthDate", "Geboortedatum"}, {"birthPlace", "Geboorteplaats"}, {"birthPlaceAndDate", "Geboorteplaats en -datum"},
            {"nationalNumber", "Rijksregisternummer"}, {"streetAndNumber", "Straat + nummer"}, {"postalCode", "Postcode"},
            {"city", "Gemeente"}, {"address", "Volledig adres"}};

    private static List<KeyInfo> person(String prefix, String who) {
        List<KeyInfo> k = new ArrayList<>();
        for (String[] p : PERSON) {
            k.add(new KeyInfo(prefix + p[0], who + ": " + p[1]));
        }
        return k;
    }

    private static List<KeyInfo> weapon(String prefix, String label) {
        List<KeyInfo> k = new ArrayList<>();
        for (String[] p : new String[][]{{"type", "soort + werking"}, {"category", "soort"}, {"make", "merk"}, {"model", "model"},
                {"makeModel", "merk + model"}, {"calibre", "kaliber"}, {"serialNumber", "serienummer"}, {"capacity", "capaciteit"},
                {"barrelLength", "lengte loop"}}) {
            k.add(new KeyInfo(prefix + p[0], label + ": " + p[1]));
        }
        return k;
    }

    // ---------------- Model 9 ----------------

    public static List<KeyInfo> model9Catalogue() {
        List<KeyInfo> k = new ArrayList<>();
        k.addAll(person("transferor.", "Overdrager"));
        k.addAll(person("acquirer.", "Verkrijger"));
        k.add(new KeyInfo("acquirerLicence.type", "Verkrijger: soort licentie (tekst)"));
        for (String t : List.of("SPORT_SHOOTER_LICENCE", "PROVISIONAL_SPORT_SHOOTER_LICENCE", "HUNTING_PERMIT")) {
            k.add(new KeyInfo("acquirerLicence.is." + t, "Vakje: verkrijger heeft " + t));
        }
        k.add(new KeyInfo("acquirerLicence.number", "Verkrijger: nummer licentie / jachtverlof"));
        k.add(new KeyInfo("acquirerLicence.expiry", "Verkrijger: licentie geldig tot"));
        k.add(new KeyInfo("acquirerLicence.categories", "Verkrijger: wapencategorieën"));
        k.addAll(weapon("weapon.", "Wapen"));
        k.add(new KeyInfo("transfer.date", "Datum overdracht"));
        k.add(new KeyInfo("transfer.place", "Plaats"));
        k.add(new KeyInfo("transfer.placeAndDate", "Plaats en datum"));
        k.add(new KeyInfo(Model4Data.SIGNATURE_IMAGE, "Uw handtekening (afbeelding in dit veld)"));
        return k;
    }

    public record PersonData(String lastName, String firstName, LocalDate birthDate, String birthPlace, String nationalNumber,
                             String street, String houseNumber, String box, String postalCode, String city) {
        static PersonData of(User u) {
            return new PersonData(u.lastName, u.firstName, u.birthDate, u.birthPlace, u.nationalNumber, u.street,
                    u.houseNumber, u.box, u.postalCode, u.city);
        }

        static PersonData of(Model9Payload.Party p) {
            return new PersonData(p.lastName(), p.firstName(), p.birthDate(), p.birthPlace(), p.nationalNumber(), p.street(),
                    p.houseNumber(), p.box(), p.postalCode(), p.city());
        }

        String fullName() {
            return Model4Data.join(" ", lastName, firstName);
        }

        String streetAndNumber(String lang) {
            return (Model4Data.join(" ", street, houseNumber) + (box == null || box.isBlank() ? ""
                    : ("fr".equals(lang) ? " bte " : " bus ") + box)).trim();
        }

        String address(String lang) {
            return Model4Data.join(", ", streetAndNumber(lang), Model4Data.join(" ", postalCode, city));
        }

        String birth() {
            return Model4Data.join(", ", birthPlace, Model4Data.date(birthDate));
        }
    }

    static void person(Map<String, String> m, String prefix, PersonData p, String lang) {
        m.put(prefix + "lastName", Model4Data.nz(p.lastName()));
        m.put(prefix + "firstName", Model4Data.nz(p.firstName()));
        m.put(prefix + "fullName", p.fullName());
        m.put(prefix + "birthDate", Model4Data.date(p.birthDate()));
        m.put(prefix + "birthPlace", Model4Data.nz(p.birthPlace()));
        m.put(prefix + "birthPlaceAndDate", p.birth());
        m.put(prefix + "nationalNumber", Model4Data.nz(p.nationalNumber()));
        m.put(prefix + "streetAndNumber", p.streetAndNumber(lang));
        m.put(prefix + "postalCode", Model4Data.nz(p.postalCode()));
        m.put(prefix + "city", Model4Data.nz(p.city()));
        m.put(prefix + "address", p.address(lang));
    }

    /** Data for one weapon of a Model 9 (one form per weapon). */
    public static Map<String, String> model9(User me, Model9Payload p, Model4Payload.WeaponItem w, String lang) {
        Map<String, String> m = new LinkedHashMap<>();
        PersonData mine = PersonData.of(me);
        PersonData other = PersonData.of(p.otherParty());
        person(m, "transferor.", p.iAmTransferor() ? mine : other, lang);
        person(m, "acquirer.", p.iAmTransferor() ? other : mine, lang);
        String type = p.acquirerLicenceType() == null ? "" : p.acquirerLicenceType();
        m.put("acquirerLicence.type", type.isEmpty() ? "" : Labels.t(lang, "lic." + type));
        for (String t : List.of("SPORT_SHOOTER_LICENCE", "PROVISIONAL_SPORT_SHOOTER_LICENCE", "HUNTING_PERMIT")) {
            m.put("acquirerLicence.is." + t, t.equals(type) ? "X" : "");
        }
        m.put("acquirerLicence.number", Model4Data.nz(p.acquirerLicenceNumber()));
        m.put("acquirerLicence.expiry", Model4Data.date(p.acquirerLicenceExpiry()));
        m.put("acquirerLicence.categories", Model4Data.nz(p.acquirerCategories()));
        Model4Data.weapon(m, "weapon.", w, lang);
        LocalDate d = p.transferDate() == null ? LocalDate.now() : p.transferDate();
        String place = p.place() == null || p.place().isBlank() ? Model4Data.nz(me.city) : p.place().trim();
        m.put("transfer.date", Model4Data.date(d));
        m.put("transfer.place", place);
        m.put("transfer.placeAndDate", Model4Data.join(", ", place, Model4Data.date(d)));
        return m;
    }

    // ---------------- European firearms pass ----------------

    public static List<KeyInfo> efpCatalogue() {
        List<KeyInfo> k = new ArrayList<>(Model4Data.catalogue().stream().filter(x -> x.key().startsWith("applicant.")).toList());
        for (String t : List.of("NEW", "MODIFY", "RENEWAL")) {
            k.add(new KeyInfo("efp.is." + t, "Vakje: " + t));
        }
        k.add(new KeyInfo("efp.passNumber", "Nummer huidige pas"));
        k.add(new KeyInfo("efp.passExpiry", "Huidige pas geldig tot"));
        for (int i = 1; i <= Model4Data.MAX_WEAPONS; i++) {
            k.addAll(weapon("add" + i + ".", "Bijvoegen " + i));
        }
        for (int i = 1; i <= Model4Data.MAX_WEAPONS; i++) {
            k.addAll(weapon("remove" + i + ".", "Schrappen " + i));
        }
        for (String a : EfpPayload.ATTACHMENTS) {
            k.add(new KeyInfo("attachment.is." + a, "Vakje: bijlage " + a));
        }
        k.add(new KeyInfo("sign.place", "Plaats"));
        k.add(new KeyInfo("sign.date", "Datum"));
        k.add(new KeyInfo("sign.placeAndDate", "Plaats en datum"));
        k.add(new KeyInfo(Model4Data.SIGNATURE_IMAGE, "Handtekening aanvrager (afbeelding in dit veld)"));
        k.add(new KeyInfo("authority", "Bevoegde overheid"));
        return k;
    }

    public static Map<String, String> efp(User me, EfpPayload p, String lang) {
        Map<String, String> m = new LinkedHashMap<>();
        Model4Data.applicant(m, me, lang);
        for (String t : List.of("NEW", "MODIFY", "RENEWAL")) {
            m.put("efp.is." + t, t.equals(p.requestType()) ? "X" : "");
        }
        m.put("efp.passNumber", Model4Data.nz(p.passNumber()));
        m.put("efp.passExpiry", Model4Data.date(p.passExpiry()));
        for (int i = 0; i < Math.min(p.addList().size(), Model4Data.MAX_WEAPONS); i++) {
            Model4Data.weapon(m, "add" + (i + 1) + ".", p.addList().get(i), lang);
        }
        for (int i = 0; i < Math.min(p.removeList().size(), Model4Data.MAX_WEAPONS); i++) {
            Model4Data.weapon(m, "remove" + (i + 1) + ".", p.removeList().get(i), lang);
        }
        List<String> att = p.attachments() == null ? List.of() : p.attachments();
        for (String a : EfpPayload.ATTACHMENTS) {
            m.put("attachment.is." + a, att.contains(a) ? "X" : "");
        }
        LocalDate d = p.date() == null ? LocalDate.now() : p.date();
        String place = p.place() == null || p.place().isBlank() ? Model4Data.nz(me.city) : p.place().trim();
        m.put("sign.place", place);
        m.put("sign.date", Model4Data.date(d));
        m.put("sign.placeAndDate", Model4Data.join(", ", place, Model4Data.date(d)));
        m.put("authority", p.province().authority(lang));
        return m;
    }
}
