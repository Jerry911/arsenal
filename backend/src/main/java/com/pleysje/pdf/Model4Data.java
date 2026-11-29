package com.pleysje.pdf;

import com.pleysje.domain.Enums.ActionType;
import com.pleysje.domain.Enums.Model4Reason;
import com.pleysje.domain.Enums.WeaponCategory;
import com.pleysje.domain.HouseholdMember;
import com.pleysje.domain.User;
import com.pleysje.domain.Weapon;
import java.math.BigDecimal;
import java.math.RoundingMode;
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
    /** Other weapons already kept at the applicant's address (from the inventory), listed on some forms. */
    public static final int MAX_INVENTORY = 12;
    /** Household members (cohabitants) chosen in the wizard, listed on some forms. */
    public static final int MAX_COHABITANTS = 6;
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
            k.add(new KeyInfo(p + "summary", "Wapen " + i + ": merk model, kaliber, nr. serienummer"));
            if (i == 1) {
                k.add(new KeyInfo(p + "barrelLengthCm", "Wapen " + i + ": lengte loop (cm)"));
                k.add(new KeyInfo(p + "totalLengthCm", "Wapen " + i + ": totale lengte (cm)"));
                k.add(new KeyInfo(p + "barrelLengthText", "Wapen " + i + ": lengte loop met eenheid (\"120 mm\")"));
                k.add(new KeyInfo(p + "totalLengthText", "Wapen " + i + ": totale lengte met eenheid"));
                k.add(new KeyInfo(p + "categoryCode", "Wapen " + i + ": soort als code (PISTOL, REVOLVER, RIFLE, CARBINE, SHOTGUN, ...)"));
                k.add(new KeyInfo(p + "actionCode", "Wapen " + i + ": werking als code (SEMI_AUTOMATIC, BOLT_ACTION, ...)"));
                k.add(new KeyInfo(p + "isLong", "Vakje: wapen " + i + " is een lang wapen"));
                k.add(new KeyInfo(p + "isRifled", "Vakje: wapen " + i + " heeft een getrokken loop"));
                k.add(new KeyInfo(p + "isSmoothBore", "Vakje: wapen " + i + " heeft een gladde loop"));
                for (WeaponCategory c : WeaponCategory.values()) {
                    k.add(new KeyInfo(p + "is." + c.name(), "Vakje: wapen " + i + " soort " + c.name()));
                }
                for (ActionType a : ActionType.values()) {
                    k.add(new KeyInfo(p + "is." + a.name(), "Vakje: wapen " + i + " werking " + a.name()));
                }
            }
        }
        k.add(new KeyInfo("weaponN.*", "Wapen 2 tot " + MAX_WEAPONS + ": dezelfde sleutels als wapen 1 (weapon2.make, weapon2.is.PISTOL, ...)"));
        k.add(new KeyInfo("inventory.count", "Aantal andere wapens op het adres (uit de inventaris)"));
        String inv = "inventory1.";
        k.add(new KeyInfo(inv + "make", "Ander wapen 1: merk"));
        k.add(new KeyInfo(inv + "model", "Ander wapen 1: model"));
        k.add(new KeyInfo(inv + "makeModel", "Ander wapen 1: merk + model"));
        k.add(new KeyInfo(inv + "summary", "Ander wapen 1: merk model, kaliber, nr. serienummer"));
        k.add(new KeyInfo(inv + "type", "Ander wapen 1: soort + werking"));
        k.add(new KeyInfo(inv + "category", "Ander wapen 1: soort"));
        k.add(new KeyInfo(inv + "categoryCode", "Ander wapen 1: soort als code"));
        k.add(new KeyInfo(inv + "action", "Ander wapen 1: werking"));
        k.add(new KeyInfo(inv + "actionCode", "Ander wapen 1: werking als code"));
        k.add(new KeyInfo(inv + "calibre", "Ander wapen 1: kaliber"));
        k.add(new KeyInfo(inv + "serialNumber", "Ander wapen 1: serienummer"));
        k.add(new KeyInfo(inv + "barrelLengthCm", "Ander wapen 1: lengte loop (cm)"));
        k.add(new KeyInfo(inv + "totalLengthCm", "Ander wapen 1: totale lengte (cm)"));
        k.add(new KeyInfo(inv + "foldingStock", "Ander wapen 1: plooibare kolf (Ja/Nee)"));
        k.add(new KeyInfo(inv + "legalBasis", "Ander wapen 1: grond van bezit (tekst)"));
        k.add(new KeyInfo(inv + "legalBasisCode", "Ander wapen 1: grond van bezit als code (MODEL4, SPORT_SHOOTER_LICENCE, HUNTING_PERMIT, ...)"));
        k.add(new KeyInfo(inv + "licenceNumber", "Ander wapen 1: vergunningsnummer"));
        k.add(new KeyInfo("inventoryN.*", "Andere wapens 2 tot " + MAX_INVENTORY + ": dezelfde sleutels (inventory2.make, ...)"));
        k.add(new KeyInfo("cohabitants.count", "Aantal gekozen gezinsleden"));
        String co = "cohabitant1.";
        k.add(new KeyInfo(co + "lastName", "Gezinslid 1: naam"));
        k.add(new KeyInfo(co + "firstName", "Gezinslid 1: voornaam"));
        k.add(new KeyInfo(co + "fullName", "Gezinslid 1: voornaam + naam"));
        k.add(new KeyInfo(co + "relationship", "Gezinslid 1: verwantschap"));
        k.add(new KeyInfo(co + "summary", "Gezinslid 1: naam, voornaam (verwantschap)"));
        k.add(new KeyInfo(co + "birthDate", "Gezinslid 1: geboortedatum"));
        k.add(new KeyInfo(co + "birthPlace", "Gezinslid 1: geboorteplaats"));
        k.add(new KeyInfo(co + "nationalNumber", "Gezinslid 1: rijksregisternummer"));
        k.add(new KeyInfo("cohabitantN.*", "Gezinsleden 2 tot " + MAX_COHABITANTS + ": dezelfde sleutels"));
        k.add(new KeyInfo("reason.code", "Wettige reden als code (SPORT_SHOOTING, HUNTING, PASSIVE_POSSESSION, ...)"));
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
        k.add(new KeyInfo("seller.summary", "Verkoper: naam, erkenningsnummer, adres"));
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

        m.put("reason.code", p.reason().name());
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
        m.put("seller.summary", p.seller() == null ? "" : join(", ", p.seller().name(), p.seller().approvalNumber(), p.seller().address()));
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
        m.put(pre + "summary", summary(w.make(), w.model(), w.calibre(), w.serialNumber(), lang));
        traits(m, pre, w.category(), w.actionType(), w.barrelLengthMm(), w.totalLengthMm());
    }

    /** Codes, tick boxes and lengths in cm that official forms ask for. */
    private static void traits(Map<String, String> m, String pre, WeaponCategory cat, ActionType action, Integer barrelMm, Integer totalMm) {
        m.put(pre + "categoryCode", cat == null ? "" : cat.name());
        m.put(pre + "actionCode", action == null ? "" : action.name());
        for (WeaponCategory c : WeaponCategory.values()) {
            m.put(pre + "is." + c.name(), c == cat ? "X" : "");
        }
        for (ActionType a : ActionType.values()) {
            m.put(pre + "is." + a.name(), a == action ? "X" : "");
        }
        boolean isLong = cat == WeaponCategory.RIFLE || cat == WeaponCategory.CARBINE || cat == WeaponCategory.SHOTGUN;
        m.put(pre + "isLong", isLong ? "X" : "");
        m.put(pre + "isRifled", cat == WeaponCategory.RIFLE || cat == WeaponCategory.CARBINE ? "X" : "");
        m.put(pre + "isSmoothBore", cat == WeaponCategory.SHOTGUN ? "X" : "");
        m.put(pre + "barrelLengthCm", cm(barrelMm));
        m.put(pre + "totalLengthCm", cm(totalMm));
        m.put(pre + "barrelLengthText", barrelMm == null ? "" : barrelMm + " mm");
        m.put(pre + "totalLengthText", totalMm == null ? "" : totalMm + " mm");
    }

    /** "Glock 17, 9x19, nr. ABC123": one line describing a weapon. */
    static String summary(String make, String model, String calibre, String serial, String lang) {
        String s = join(", ", join(" ", make, model), calibre);
        if (serial != null && !serial.isBlank()) {
            s = join(", ", s, ("fr".equals(lang) ? "n° " : "nr. ") + serial.trim());
        }
        return s;
    }

    static String cm(Integer mm) {
        if (mm == null) {
            return "";
        }
        return new BigDecimal(mm).divide(BigDecimal.TEN, 1, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString().replace('.', ',');
    }

    /** Other weapons kept at the address: inventory1.* ... (owned weapons that are not part of this request). */
    public static void inventory(Map<String, String> m, List<Weapon> owned, String lang) {
        m.put("inventory.count", String.valueOf(owned.size()));
        for (int i = 0; i < Math.min(owned.size(), MAX_INVENTORY); i++) {
            Weapon w = owned.get(i);
            String pre = "inventory" + (i + 1) + ".";
            String cat = Labels.category(lang, w.category);
            String act = Labels.action(lang, w.actionType);
            m.put(pre + "make", nz(w.make));
            m.put(pre + "model", nz(w.model));
            m.put(pre + "makeModel", join(" - ", w.make, w.model));
            m.put(pre + "category", cat);
            m.put(pre + "action", act);
            m.put(pre + "type", act.isEmpty() ? cat : cat + " " + act);
            m.put(pre + "calibre", nz(w.calibre));
            m.put(pre + "serialNumber", nz(w.serialNumber));
            m.put(pre + "capacity", w.capacity == null ? "" : w.capacity.toString());
            m.put(pre + "foldingStock", "fr".equals(lang) ? (w.foldingStock ? "Oui" : "Non") : (w.foldingStock ? "Ja" : "Nee"));
            m.put(pre + "legalBasisCode", w.legalBasis == null ? "" : w.legalBasis.name());
            m.put(pre + "legalBasis", w.legalBasis == null ? "" : Labels.t(lang, "basis." + w.legalBasis.name()));
            m.put(pre + "licenceNumber", "");
            m.put(pre + "summary", summary(w.make, w.model, w.calibre, w.serialNumber, lang));
            traits(m, pre, w.category, w.actionType, w.barrelLengthMm, w.totalLengthMm);
        }
    }

    /** Household members chosen in the wizard: cohabitant1.* ... */
    public static void cohabitants(Map<String, String> m, List<HouseholdMember> people) {
        m.put("cohabitants.count", String.valueOf(people.size()));
        for (int i = 0; i < Math.min(people.size(), MAX_COHABITANTS); i++) {
            HouseholdMember h = people.get(i);
            String pre = "cohabitant" + (i + 1) + ".";
            m.put(pre + "lastName", nz(h.lastName));
            m.put(pre + "firstName", nz(h.firstName));
            m.put(pre + "fullName", h.fullName());
            m.put(pre + "relationship", nz(h.relationship));
            m.put(pre + "summary", join(", ", h.lastName, h.firstName) + (isBlank(h.relationship) ? "" : " (" + h.relationship.trim() + ")"));
            m.put(pre + "birthDate", date(h.birthDate));
            m.put(pre + "birthPlace", nz(h.birthPlace));
            m.put(pre + "nationalNumber", nz(h.nationalNumber));
        }
    }

    private static boolean isBlank(String s) {
        return s == null || s.isBlank();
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
