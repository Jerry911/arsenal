package com.pleysje.domain;

/**
 * The authorities that handle weapon licence requests: the ten provincial governors
 * and, for the Brussels-Capital Region, the Hoge Ambtenaar / Haut Fonctionnaire.
 */
public enum Province {
    ANTWERPEN("Antwerpen", "Anvers", "nl"),
    LIMBURG("Limburg", "Limbourg", "nl"),
    OOST_VLAANDEREN("Oost-Vlaanderen", "Flandre-Orientale", "nl"),
    WEST_VLAANDEREN("West-Vlaanderen", "Flandre-Occidentale", "nl"),
    VLAAMS_BRABANT("Vlaams-Brabant", "Brabant flamand", "nl"),
    BRABANT_WALLON("Waals-Brabant", "Brabant wallon", "fr"),
    HAINAUT("Henegouwen", "Hainaut", "fr"),
    LIEGE("Luik", "Liège", "fr"),
    LUXEMBOURG("Luxemburg", "Luxembourg", "fr"),
    NAMUR("Namen", "Namur", "fr"),
    BRUSSELS("Brussel-Hoofdstad", "Bruxelles-Capitale", null);

    private final String nameNl;
    private final String nameFr;
    /** Language of the form; null means bilingual (the applicant chooses). */
    private final String formLanguage;

    Province(String nameNl, String nameFr, String formLanguage) {
        this.nameNl = nameNl;
        this.nameFr = nameFr;
        this.formLanguage = formLanguage;
    }

    public String nameNl() {
        return nameNl;
    }

    public String nameFr() {
        return nameFr;
    }

    /** Language the form is generated in, using the applicant's language for Brussels. */
    public String formLanguage(String userLanguage) {
        if (formLanguage != null) {
            return formLanguage;
        }
        return "fr".equals(userLanguage) ? "fr" : "nl";
    }

    public String displayName(String lang) {
        return "fr".equals(lang) ? nameFr : nameNl;
    }

    public String authority(String lang) {
        if (this == BRUSSELS) {
            return "fr".equals(lang)
                    ? "Le Haut Fonctionnaire de l'agglomération bruxelloise - Service Armes"
                    : "De Hoge Ambtenaar van de Brusselse Agglomeratie - Dienst Wapens";
        }
        return "fr".equals(lang)
                ? "Monsieur/Madame le/la Gouverneur(e) de la province de " + nameFr + " - Service Armes"
                : "De Gouverneur van de provincie " + nameNl + " - Dienst Wapens";
    }

    /** Guess the province from a Belgian postal code. */
    public static Province fromPostalCode(String postalCode) {
        if (postalCode == null || !postalCode.trim().matches("\\d{4}")) {
            return null;
        }
        int pc = Integer.parseInt(postalCode.trim());
        if (pc >= 1000 && pc <= 1299) return BRUSSELS;
        if (pc >= 1300 && pc <= 1499) return BRABANT_WALLON;
        if (pc >= 1500 && pc <= 1999) return VLAAMS_BRABANT;
        if (pc >= 2000 && pc <= 2999) return ANTWERPEN;
        if (pc >= 3000 && pc <= 3499) return VLAAMS_BRABANT;
        if (pc >= 3500 && pc <= 3999) return LIMBURG;
        if (pc >= 4000 && pc <= 4999) return LIEGE;
        if (pc >= 5000 && pc <= 5999) return NAMUR;
        if (pc >= 6000 && pc <= 6599) return HAINAUT;
        if (pc >= 6600 && pc <= 6999) return LUXEMBOURG;
        if (pc >= 7000 && pc <= 7999) return HAINAUT;
        if (pc >= 8000 && pc <= 8999) return WEST_VLAANDEREN;
        if (pc >= 9000 && pc <= 9999) return OOST_VLAANDEREN;
        return null;
    }
}
