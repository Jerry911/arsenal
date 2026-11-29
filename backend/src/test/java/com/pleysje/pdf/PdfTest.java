package com.pleysje.pdf;

import static org.assertj.core.api.Assertions.assertThat;

import com.pleysje.domain.Enums.ActionType;
import com.pleysje.domain.Enums.Model4Reason;
import com.pleysje.domain.Enums.WeaponCategory;
import com.pleysje.domain.Province;
import com.pleysje.domain.User;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;

class PdfTest {

    static User user() {
        User u = new User();
        u.firstName = "Jérôme";
        u.lastName = "Van den Broeck";
        u.birthDate = LocalDate.of(1990, 1, 2);
        u.birthPlace = "Liège";
        u.nationalNumber = "90.01.02-123.45";
        u.street = "Rue Haute";
        u.houseNumber = "5";
        u.postalCode = "4000";
        u.city = "Liège";
        u.email = "j@example.be";
        return u;
    }

    static Model4Payload payload(Province p) {
        return new Model4Payload(p, null, Model4Reason.SPORT_SHOOTING, null,
                List.of(new Model4Payload.WeaponItem(null, WeaponCategory.PISTOL, ActionType.SEMI_AUTOMATIC, "CZ",
                        "75 SP-01", "9x19mm", "B123", 18, 114, null, false)),
                new Model4Payload.Seller("DEALER", "Armurerie Test", "AG-1", "Liège"), "TS-1", null, "Club",
                null, "Liège", LocalDate.of(2026, 11, 29), List.of("ID_COPY"), null, false, List.of(), false);
    }

    @Test
    void builtInLayoutContainsTheData() throws Exception {
        Map<String, String> data = Model4Data.build(user(), payload(Province.LIEGE), "fr");
        byte[] pdf = new BuiltInModel4Pdf().render(data, payload(Province.LIEGE), "fr", "Place Saint-Lambert 18A\n4000 Liège", null);
        try (PDDocument doc = Loader.loadPDF(pdf)) {
            String text = new PDFTextStripper().getText(doc);
            assertThat(text).contains("MODÈLE 4", "Van den Broeck", "Jérôme", "90.01.02-123.45", "CZ - 75 SP-01", "B123",
                    "Gouverneur", "Liège");
        }
    }

    @Test
    void officialTemplateIsFilledThroughTheMapping() throws Exception {
        byte[] form = TestForms.fillableForm();
        List<TemplateFiller.FieldInfo> fields = TemplateFiller.fields(form);
        assertThat(fields).extracting(TemplateFiller.FieldInfo::name).contains("Naam", "Voornaam", "Reden sportschieten");
        // suggestions: "Voornaam" must not be mistaken for "Naam"
        assertThat(fields).filteredOn(f -> f.name().equals("Voornaam")).first()
                .extracting(TemplateFiller.FieldInfo::suggestion).isEqualTo("applicant.firstName");
        assertThat(fields).filteredOn(f -> f.name().equals("Naam")).first()
                .extracting(TemplateFiller.FieldInfo::suggestion).isEqualTo("applicant.lastName");

        Map<String, String> data = Model4Data.build(user(), payload(Province.LIEGE), "fr");
        byte[] filled = TemplateFiller.fill(form, Map.of("Naam", "applicant.lastName", "Voornaam", "applicant.firstName",
                "Kaliber", "weapon1.calibre", "Reden sportschieten", "reason.is.SPORT_SHOOTING", "Gemeente", "=Vaste tekst"),
                data, false);
        try (PDDocument doc = Loader.loadPDF(filled)) {
            var acro = doc.getDocumentCatalog().getAcroForm();
            assertThat(acro.getField("Naam").getValueAsString()).isEqualTo("Van den Broeck");
            assertThat(acro.getField("Voornaam").getValueAsString()).isEqualTo("Jérôme");
            assertThat(acro.getField("Kaliber").getValueAsString()).isEqualTo("9x19mm");
            assertThat(acro.getField("Gemeente").getValueAsString()).isEqualTo("Vaste tekst");
            assertThat(((org.apache.pdfbox.pdmodel.interactive.form.PDCheckBox) acro.getField("Reden sportschieten")).isChecked()).isTrue();
        }
    }

    static byte[] png() throws Exception {
        java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(200, 60, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        var g = img.createGraphics();
        g.setColor(java.awt.Color.BLACK);
        g.drawLine(10, 50, 190, 10);
        g.dispose();
        var out = new java.io.ByteArrayOutputStream();
        javax.imageio.ImageIO.write(img, "png", out);
        return out.toByteArray();
    }

    @Test
    void model9HasThreeCopiesPerWeapon() throws Exception {
        var p = new Model9Payload(Province.ANTWERPEN, "nl", "TRANSFEROR", new Model9Payload.Party("Janssens", "Marie", null, "Brugge",
                null, "Kerkplein", "1", null, "8000", "Brugge"), "SPORT_SHOOTER_LICENCE", "SSL-1", null, "B",
                payload(Province.ANTWERPEN).weapons(), LocalDate.of(2026, 11, 29), "Gent", false, true);
        var data = List.of(FormData.model9(user(), p, p.weapons().getFirst(), "nl"));
        byte[] pdf = new Model9Pdf().render(data, "nl", png(), null);
        try (PDDocument doc = Loader.loadPDF(pdf)) {
            assertThat(doc.getNumberOfPages()).isEqualTo(3);
            String text = new PDFTextStripper().getText(doc);
            assertThat(text).contains("MODEL 9", "Exemplaar voor de gouverneur", "Exemplaar voor de verkrijger",
                    "Exemplaar voor de overdrager", "Janssens Marie", "Van den Broeck", "SSL-1", "B123");
        }
    }

    @Test
    void europeanFirearmsPass() throws Exception {
        var p = new EfpPayload(Province.LIEGE, null, "RENEWAL", "EFP-77", null, payload(Province.LIEGE).weapons(), List.of(),
                "Liège", LocalDate.of(2026, 11, 29), List.of("PHOTO"), null, false);
        byte[] pdf = new EfpPdf().render(FormData.efp(user(), p, "fr"), p, "fr", null, null);
        try (PDDocument doc = Loader.loadPDF(pdf)) {
            assertThat(new PDFTextStripper().getText(doc)).contains("CARTE EUROPÉENNE", "EFP-77", "CZ - 75 SP-01", "Prolongation");
        }
    }

    @Test
    void cohabitantDeclarationsAndSignatureImageInTemplate() throws Exception {
        byte[] coh = new CohabitantPdf().render("nl", "Jérôme Van den Broeck", "Rue Haute 5, 4000 Liège", 1, "CZ 75 SP-01",
                "Liège", "29/11/2026", List.of(new CohabitantPdf.Person("Anna Peeters", "Gent", "01/01/1990", null, png())));
        byte[] filled = TemplateFiller.fill(TestForms.fillableForm(), Map.of("Naam", Model4Data.SIGNATURE_IMAGE), Map.of(), false,
                Map.of(Model4Data.SIGNATURE_IMAGE, png()));
        byte[] merged = TemplateFiller.merge(List.of(filled, coh));
        try (PDDocument doc = Loader.loadPDF(merged)) {
            assertThat(doc.getNumberOfPages()).isEqualTo(2);
            assertThat(new PDFTextStripper().getText(doc)).contains("MEDEBEWONER", "Anna Peeters", "akkoord");
        }
    }
}
