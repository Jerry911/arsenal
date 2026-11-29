package com.pleysje.pdf;

import static org.assertj.core.api.Assertions.assertThat;

import com.pleysje.domain.Province;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** Every key offered in the mapping editor must really be filled in, otherwise a mapped field stays empty. */
class DataKeysTest {

    private static void allKeysPresent(List<Model4Data.KeyInfo> catalogue, Map<String, String> data) {
        for (Model4Data.KeyInfo k : catalogue) {
            if (k.key().equals(Model4Data.SIGNATURE_IMAGE)) {
                continue;
            }
            assertThat(data).as("data key " + k.key()).containsKey(k.key());
        }
    }

    static Model4Payload sixWeapons() {
        var p = PdfTest.payload(Province.LIEGE);
        var w = p.weapons().getFirst();
        return new Model4Payload(p.province(), p.language(), p.reason(), p.reasonDetails(), List.of(w, w, w, w, w, w), p.seller(),
                p.sportLicenceNumber(), p.sportLicenceExpiry(), p.clubName(), p.huntingPermitNumber(), p.place(), p.date(),
                p.attachments(), p.remarks(), false, List.of(), false);
    }

    @Test
    void model4() {
        allKeysPresent(Model4Data.catalogue(), Model4Data.build(PdfTest.user(), sixWeapons(), "nl"));
    }

    @Test
    void model9() {
        var p = new Model9Payload(Province.LIEGE, "fr", "ACQUIRER", new Model9Payload.Party("A", "B", null, null, null, null, null,
                null, null, null), "HUNTING_PERMIT", "J-1", null, null, sixWeapons().weapons(), null, null, false, false);
        Map<String, String> d = FormData.model9(PdfTest.user(), p, p.weapons().getFirst(), "fr");
        allKeysPresent(FormData.model9Catalogue(), d);
        // I am the acquirer here, so my name is on the acquirer side
        assertThat(d.get("acquirer.lastName")).isEqualTo("Van den Broeck");
        assertThat(d.get("transferor.lastName")).isEqualTo("A");
        assertThat(d.get("acquirerLicence.is.HUNTING_PERMIT")).isEqualTo("X");
        assertThat(d.get("acquirerLicence.type")).isEqualTo("Permis de chasse");
    }

    @Test
    void efp() {
        var w = sixWeapons().weapons();
        var p = new EfpPayload(Province.BRUSSELS, "nl", "MODIFY", "P1", null, w, w, null, null, List.of("PHOTO"), null, false);
        Map<String, String> d = FormData.efp(PdfTest.user(), p, "nl");
        allKeysPresent(FormData.efpCatalogue(), d);
        assertThat(d.get("efp.is.MODIFY")).isEqualTo("X");
        assertThat(d.get("authority")).contains("Hoge Ambtenaar");
    }

    @Test
    void model4KeyValues() {
        Map<String, String> d = Model4Data.build(PdfTest.user(), PdfTest.payload(Province.LIEGE), "fr");
        assertThat(d).containsEntry("applicant.birthDate", "02/01/1990")
                .containsEntry("applicant.birthDay", "02")
                .containsEntry("applicant.nationalNumberDigits", "90010212345")
                .containsEntry("weapon1.makeModel", "CZ - 75 SP-01")
                .containsEntry("reason.is.SPORT_SHOOTING", "X")
                .containsEntry("reason.is.HUNTING", "")
                .containsEntry("seller.is.DEALER", "X")
                .containsEntry("sign.date", "29/11/2026");
        assertThat(d.get("authority")).startsWith("Monsieur/Madame le/la Gouverneur(e) de la province de Liège");
    }
}
