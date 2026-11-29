package com.pleysje.pdf;

import com.pleysje.domain.Enums.Model4Reason;
import com.pleysje.domain.User;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Flattens the profile and the wizard answers to "data keys". The keys are what an administrator
 * maps onto the fields of an official province PDF.
 */
public final class Model4Data {

    public static final int MAX_WEAPONS = 6;
    /** Special mapping value: draw the signature image on the field's position. */
    public static final String SIGNATURE_IMAGE = "sign.signatureImage";
    private static final DateTimeFormatter BE_DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private Model4Data() {
    }

    public record KeyInfo(String key, String description) {
    }

    /** All keys, with a short description, for the mapping editor. */
    public static List<KeyInfo> catalogue() {
        List<KeyInfo> k = new ArrayList<>();
        k.add(new KeyInfo("applicant.lastName", "Naam / Nom"));
        k.add(new KeyInfo("applicant.firstName", "Voornaam / Prénom"));
        k.add(new KeyInfo("applicant.fullName", "Naam + voornaam / Nom + prénom"));
        k.add(new KeyInfo("applicant.birthDate", "Geboortedatum dd/mm/jjjj"));
        k.add(new KeyInfo("applicant.birthDay", "Geboortedag (dd)"));
        k.add(new KeyInfo("applicant.birthMonth", "Geboortemaand (mm)"));
        k.add(new KeyInfo("applicant.birthYear", "Geboortejaar (jjjj)"));
        k.add(new KeyInfo("applicant.birthPlace", "Geboorteplaats"));
        k.add(new KeyInfo("applicant.birthPlaceAndDate", "Geboorteplaats en -datum"));
        k.add(new KeyInfo("applicant.nationalNumber", "Rijksregisternummer (00.00.00-000.00)"));
        k.add(new KeyInfo("applicant.nationalNumberDigits", "Rijksregisternummer (11 cijfers)"));
        k.add(new KeyInfo("applicant.nationality", "Nationaliteit"));
        k.add(new KeyInfo("applicant.profession", "Beroep"));
        k.add(new KeyInfo("applicant.street", "Straat"));
        k.add(new KeyInfo("applicant.houseNumber", "Huisnummer"));
        k.add(new KeyInfo("applicant.box", "Bus"));
        k.add(new KeyInfo("applicant.streetAndNumber", "Straat + nummer + bus"));
        k.add(new KeyInfo("applicant.postalCode", "Postcode"));
        k.add(new KeyInfo("applicant.city", "Gemeente"));
        k.add(new KeyInfo("applicant.postalCodeAndCity", "Postcode + gemeente"));
        k.add(new KeyInfo("applicant.country", "Land"));
        k.add(new KeyInfo("applicant.address", "Volledig adres"));
        k.add(new KeyInfo("applicant.phone", "Telefoon"));
        k.add(new KeyInfo("applicant.mobile", "Gsm"));
        k.add(new KeyInfo("applicant.email", "E-mail"));
        k.add(new KeyInfo("weapons.count", "Aantal wapens"));
        for (int i = 1; i <= MAX_WEAPONS; i++) {
            String p = "weapon" + i + ".";
            k.add(new KeyInfo(p + "type", "Wapen " + i + ": soort + werking"));
            k.add(new KeyInfo(p + "category", "Wapen " + i + ": soort"));
            k.add(new KeyInfo(p + "action", "Wapen " + i + ": werking"));
            k.add(new KeyInfo(p + "make", "Wapen " + i + ": merk"));
            k.add(new KeyInfo(p + "model", "Wapen " + i + ": model"));
            k.add(new KeyInfo(p + "makeModel", "Wapen " + i + ": merk + model"));
            k.add(new KeyInfo(p + "calibre", "Wapen " + i + ": kaliber"));
            k.add(new KeyInfo(p + "serialNumber", "Wapen " + i + ": serienummer"));
            k.add(new KeyInfo(p + "capacity", "Wapen " + i + ": capaciteit"));
            k.add(new KeyInfo(p + "barrelLength", "Wapen " + i + ": lengte loop (mm)"));
            k.add(new KeyInfo(p + "totalLength", "Wapen " + i + ": totale lengte (mm)"));
        }
        k.add(new KeyInfo("reason.label", "Wettige reden (tekst)"));
        k.add(new KeyInfo("reason.details", "Wettige reden: toelichting"));
        for (Model4Reason r : Model4Reason.values()) {
            k.add(new KeyInfo("reason.is." + r.name(), "Vakje: reden " + r.name()));
        }
        k.add(new KeyInfo("seller.typeLabel", "Herkomst (tekst)"));
        for (String t : List.of("DEALER", "PRIVATE", "INHERITANCE", "OTHER")) {
            k.add(new KeyInfo("seller.is." + t, "Vakje: herkomst " + t));
        }
        k.add(new KeyInfo("seller.name", "Verkoper: naam"));
        k.add(new KeyInfo("seller.approvalNumber", "Verkoper: erkenningsnummer"));
        k.add(new KeyInfo("seller.address", "Verkoper: adres"));
        k.add(new KeyInfo("sportLicence.number", "Sportschutterslicentie nr."));
        k.add(new KeyInfo("sportLicence.expiry", "Sportschutterslicentie geldig tot"));
        k.add(new KeyInfo("club.name", "Schietclub"));
        k.add(new KeyInfo("huntingPermit.number", "Jachtverlof nr."));
        for (String a : Model4Payload.ATTACHMENTS) {
            k.add(new KeyInfo("attachment.is." + a, "Vakje: bijlage " + a));
        }
        k.add(new KeyInfo("sign.place", "Plaats ondertekening"));
        k.add(new KeyInfo("sign.date", "Datum ondertekening"));
        k.add(new KeyInfo("sign.placeAndDate", "Plaats en datum"));
        k.add(new KeyInfo(SIGNATURE_IMAGE, "Handtekening aanvrager (afbeelding in dit veld)"));
        k.add(new KeyInfo("remarks", "Opmerkingen"));
        k.add(new KeyInfo("authority", "Bevoegde overheid"));
        return k;
    }

    public static Map<String, String> build(User u, Model4Payload p, String lang) {
        Map<String, String> m = new LinkedHashMap<>();
        applicant(m, u, lang);

        List<Model4Payload.WeaponItem> ws = p.weapons();
        m.put("weapons.count", String.valueOf(ws.size()));
        for (int i = 0; i < Math.min(ws.size(), MAX_WEAPONS); i++) {
            weapon(m, "weapon" + (i + 1) + ".", ws.get(i), lang);
        }

        m.put("reason.label", Labels.reason(lang, p.reason()));
        m.put("reason.details", nz(p.reasonDetails()));
        for (Model4Reason r : Model4Reason.values()) {
            m.put("reason.is." + r.name(), r == p.reason() ? "X" : "");
        }
        String sellerType = p.seller() == null || p.seller().type() == null ? "" : p.seller().type();
        m.put("seller.typeLabel", sellerType.isEmpty() ? "" : Labels.t(lang, "seller." + sellerType));
        for (String t : List.of("DEALER", "PRIVATE", "INHERITANCE", "OTHER")) {
            m.put("seller.is." + t, t.equals(sellerType) ? "X" : "");
        }
        m.put("seller.name", p.seller() == null ? "" : nz(p.seller().name()));
        m.put("seller.approvalNumber", p.seller() == null ? "" : nz(p.seller().approvalNumber()));
        m.put("seller.address", p.seller() == null ? "" : nz(p.seller().address()));
        m.put("sportLicence.number", nz(p.sportLicenceNumber()));
        m.put("sportLicence.expiry", date(p.sportLicenceExpiry()));
        m.put("club.name", nz(p.clubName()));
        m.put("huntingPermit.number", nz(p.huntingPermitNumber()));
        List<String> att = p.attachments() == null ? List.of() : p.attachments();
        for (String a : Model4Payload.ATTACHMENTS) {
            m.put("attachment.is." + a, att.contains(a) ? "X" : "");
        }
        LocalDate d = p.date() == null ? LocalDate.now() : p.date();
        String place = p.place() == null || p.place().isBlank() ? nz(u.city) : p.place().trim();
        m.put("sign.place", place);
        m.put("sign.date", date(d));
        m.put("sign.placeAndDate", join(", ", place, date(d)));
        m.put("remarks", nz(p.remarks()));
        m.put("authority", p.province().authority(lang));
        return m;
    }

    /** Applicant (the logged in user) keys: applicant.* */
    public static void applicant(Map<String, String> m, User u, String lang) {
        m.put("applicant.lastName", nz(u.lastName));
        m.put("applicant.firstName", nz(u.firstName));
        m.put("applicant.fullName", u.fullName());
        m.put("applicant.birthDate", date(u.birthDate));
        m.put("applicant.birthDay", u.birthDate == null ? "" : "%02d".formatted(u.birthDate.getDayOfMonth()));
        m.put("applicant.birthMonth", u.birthDate == null ? "" : "%02d".formatted(u.birthDate.getMonthValue()));
        m.put("applicant.birthYear", u.birthDate == null ? "" : String.valueOf(u.birthDate.getYear()));
        m.put("applicant.birthPlace", nz(u.birthPlace));
        m.put("applicant.birthPlaceAndDate", join(", ", u.birthPlace, date(u.birthDate)));
        m.put("applicant.nationalNumber", nz(u.nationalNumber));
        m.put("applicant.nationalNumberDigits", nz(u.nationalNumber).replaceAll("\\D", ""));
        m.put("applicant.nationality", nz(u.nationality));
        m.put("applicant.profession", nz(u.profession));
        m.put("applicant.street", nz(u.street));
        m.put("applicant.houseNumber", nz(u.houseNumber));
        m.put("applicant.box", nz(u.box));
        String streetNr = join(" ", u.street, u.houseNumber) + (u.box == null ? "" : ("fr".equals(lang) ? " bte " : " bus ") + u.box);
        m.put("applicant.streetAndNumber", streetNr.trim());
        m.put("applicant.postalCode", nz(u.postalCode));
        m.put("applicant.city", nz(u.city));
        m.put("applicant.postalCodeAndCity", join(" ", u.postalCode, u.city));
        m.put("applicant.country", nz(u.country));
        m.put("applicant.address", join(", ", streetNr.trim(), join(" ", u.postalCode, u.city)));
        m.put("applicant.phone", nz(u.phone));
        m.put("applicant.mobile", nz(u.mobile));
        m.put("applicant.email", nz(u.email));

    }

    /** Keys of one weapon under the given prefix (e.g. "weapon1."). */
    public static void weapon(Map<String, String> m, String pre, Model4Payload.WeaponItem w, String lang) {
        String cat = Labels.category(lang, w.category());
        String act = Labels.action(lang, w.actionType());
        m.put(pre + "category", cat);
        m.put(pre + "action", act);
        m.put(pre + "type", act.isEmpty() ? cat : cat + " " + act);
        m.put(pre + "make", nz(w.make()));
        m.put(pre + "model", nz(w.model()));
        m.put(pre + "makeModel", join(" - ", w.make(), w.model()));
        m.put(pre + "calibre", nz(w.calibre()));
        m.put(pre + "serialNumber", nz(w.serialNumber()));
        m.put(pre + "capacity", w.capacity() == null ? "" : w.capacity().toString());
        m.put(pre + "barrelLength", w.barrelLengthMm() == null ? "" : w.barrelLengthMm().toString());
        m.put(pre + "totalLength", w.totalLengthMm() == null ? "" : w.totalLengthMm().toString());
    }

    public static String date(LocalDate d) {
        return d == null ? "" : BE_DATE.format(d);
    }

    public static String nz(String s) {
        return s == null ? "" : s;
    }

    public static String join(String sep, String... parts) {
        StringBuilder sb = new StringBuilder();
        for (String s : parts) {
            if (s != null && !s.isBlank()) {
                if (!sb.isEmpty()) {
                    sb.append(sep);
                }
                sb.append(s.trim());
            }
        }
        return sb.toString();
    }
}
