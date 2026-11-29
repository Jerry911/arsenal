package com.pleysje.service;

import com.pleysje.domain.Enums.LicenceType;
import com.pleysje.domain.Licence;
import com.pleysje.domain.User;
import java.util.Map;

/** Server side texts (e-mails, PDF labels). The web UI has its own translations. */
public final class Texts {

    private Texts() {
    }

    private static final Map<LicenceType, String[]> LICENCE_NAMES = Map.of(
            LicenceType.MODEL4, new String[]{"Wapenvergunning (model 4)", "Autorisation de détention (modèle 4)", "Firearm licence (model 4)"},
            LicenceType.SPORT_SHOOTER_LICENCE, new String[]{"Sportschutterslicentie", "Licence de tireur sportif", "Sport shooter licence"},
            LicenceType.PROVISIONAL_SPORT_SHOOTER_LICENCE, new String[]{"Voorlopige sportschutterslicentie", "Licence provisoire de tireur sportif", "Provisional sport shooter licence"},
            LicenceType.HUNTING_PERMIT, new String[]{"Jachtverlof", "Permis de chasse", "Hunting permit"},
            LicenceType.EUROPEAN_FIREARMS_PASS, new String[]{"Europese vuurwapenpas", "Carte européenne d'armes à feu", "European firearms pass"},
            LicenceType.MODEL9, new String[]{"Registratie (model 9)", "Enregistrement (modèle 9)", "Registration (model 9)"},
            LicenceType.CLUB_MEMBERSHIP, new String[]{"Clublidmaatschap", "Affiliation au club", "Club membership"},
            LicenceType.MEDICAL_CERTIFICATE, new String[]{"Medisch attest", "Certificat médical", "Medical certificate"},
            LicenceType.OTHER, new String[]{"Document", "Document", "Document"});

    static int idx(String lang) {
        return "fr".equals(lang) ? 1 : "en".equals(lang) ? 2 : 0;
    }

    public static String licenceName(LicenceType t, String lang) {
        return LICENCE_NAMES.get(t)[idx(lang)];
    }

    static String reminderSubject(String lang, Licence l, long daysLeft) {
        String name = licenceName(l.type, lang);
        return switch (idx(lang)) {
            case 1 -> "Arsenal : " + name + " expire dans " + daysLeft + " jours";
            case 2 -> "Arsenal: " + name + " expires in " + daysLeft + " days";
            default -> "Arsenal: " + name + " vervalt over " + daysLeft + " dagen";
        };
    }

    static String reminderBody(User u, Licence l, long daysLeft, String url) {
        String name = licenceName(l.type, u.language) + (l.number == null ? "" : " (" + l.number + ")");
        return switch (idx(u.language)) {
            case 1 -> """
                    Bonjour %s,

                    Votre document "%s" expire le %s (dans %d jours).
                    Pensez à demander le renouvellement à temps.

                    %s

                    Vous recevez ce message parce que les rappels sont activés dans votre profil Arsenal.
                    """.formatted(u.firstName, name, l.expiresOn, daysLeft, url);
            case 2 -> """
                    Hello %s,

                    Your document "%s" expires on %s (in %d days).
                    Remember to request a renewal in time.

                    %s

                    You receive this message because reminders are enabled in your Arsenal profile.
                    """.formatted(u.firstName, name, l.expiresOn, daysLeft, url);
            default -> """
                    Hallo %s,

                    Uw document "%s" vervalt op %s (over %d dagen).
                    Denk eraan de hernieuwing tijdig aan te vragen.

                    %s

                    U ontvangt dit bericht omdat herinneringen aan staan in uw Arsenal-profiel.
                    """.formatted(u.firstName, name, l.expiresOn, daysLeft, url);
        };
    }

    static String newMessageSubject(String lang, String from) {
        return switch (idx(lang)) {
            case 1 -> "nouveau message de " + from;
            case 2 -> "new message from " + from;
            default -> "nieuw bericht van " + from;
        };
    }

    static String newMessageBody(String lang, String from, String listing, String url) {
        String about = listing == null ? "" : " (" + listing + ")";
        return switch (idx(lang)) {
            case 1 -> "Vous avez reçu un message de " + from + about + ".\nLisez-le dans Arsenal : " + url + "/messages\n";
            case 2 -> "You received a message from " + from + about + ".\nRead it in Arsenal: " + url + "/messages\n";
            default -> "U kreeg een bericht van " + from + about + ".\nLees het in Arsenal: " + url + "/messages\n";
        };
    }

    static String wishMatchSubject(String lang, String title) {
        return switch (idx(lang)) {
            case 1 -> "nouvelle annonce pour votre liste de souhaits : " + title;
            case 2 -> "new listing for your wishlist: " + title;
            default -> "nieuw zoekertje voor uw verlanglijst: " + title;
        };
    }

    static String wishMatchBody(String lang, String keywords, String title, String url) {
        return switch (idx(lang)) {
            case 1 -> "Une nouvelle annonce correspond à votre recherche \"" + keywords + "\" : " + title + "\n" + url + "/board\n";
            case 2 -> "A new listing matches your search \"" + keywords + "\": " + title + "\n" + url + "/board\n";
            default -> "Een nieuw zoekertje past bij uw zoekopdracht \"" + keywords + "\": " + title + "\n" + url + "/board\n";
        };
    }
}
