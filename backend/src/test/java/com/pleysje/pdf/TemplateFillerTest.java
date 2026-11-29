package com.pleysje.pdf;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.interactive.form.PDCheckBox;
import org.junit.jupiter.api.Test;

class TemplateFillerTest {

    @Test
    void suggestionsForDutchAndFrenchFieldNames() {
        assertThat(TemplateFiller.suggest("Prénom", "text")).isEqualTo("applicant.firstName");
        assertThat(TemplateFiller.suggest("NOM", "text")).isEqualTo("applicant.lastName");
        assertThat(TemplateFiller.suggest("Numéro de registre national", "text")).isEqualTo("applicant.nationalNumber");
        assertThat(TemplateFiller.suggest("Lieu de naissance", "text")).isEqualTo("applicant.birthPlace");
        assertThat(TemplateFiller.suggest("Geboortedatum", "text")).isEqualTo("applicant.birthDate");
        assertThat(TemplateFiller.suggest("Code postal", "text")).isEqualTo("applicant.postalCode");
        assertThat(TemplateFiller.suggest("Kaliber wapen 1", "text")).isEqualTo("weapon1.calibre");
        assertThat(TemplateFiller.suggest("Vakje", "checkbox")).isNull();
        assertThat(TemplateFiller.suggest("xyz", "text")).isNull();
    }

    @Test
    void emptyValuesUncheckAndUnmappedFieldsStayEmpty() throws Exception {
        byte[] out = TemplateFiller.fill(TestForms.fillableForm(),
                Map.of("Reden sportschieten", "reason.is.HUNTING", "Naam", "applicant.lastName", "Bestaat niet", "x"),
                Map.of("reason.is.HUNTING", "", "applicant.lastName", "Kuypers"), false);
        try (var doc = Loader.loadPDF(out)) {
            var form = doc.getDocumentCatalog().getAcroForm();
            assertThat(((PDCheckBox) form.getField("Reden sportschieten")).isChecked()).isFalse();
            assertThat(form.getField("Naam").getValueAsString()).isEqualTo("Kuypers");
            assertThat(form.getField("Voornaam").getValueAsString()).isEmpty();
        }
    }

    @Test
    void flattenRemovesTheFields() throws Exception {
        byte[] out = TemplateFiller.fill(TestForms.fillableForm(), Map.of("Naam", "=X"), Map.of(), true);
        try (var doc = Loader.loadPDF(out)) {
            assertThat(doc.getDocumentCatalog().getAcroForm().getFields()).isEmpty();
        }
    }

    @Test
    void accentsSurviveAndStripAccentsWorks() {
        assertThat(TemplateFiller.stripAccents("Jérôme Liège Ł")).isEqualTo("Jerome Liege ?");
    }

    @Test
    void mappingExpressions() {
        Map<String, String> d = Map.of("a", "", "b", "B", "cat", "PISTOL", "yes", "X", "no", "", "nee", "nee");
        assertThat(TemplateFiller.eval("b", d)).isEqualTo("B");
        assertThat(TemplateFiller.eval("missing", d)).isEmpty();
        assertThat(TemplateFiller.eval("=letterlijk", d)).isEqualTo("letterlijk");
        assertThat(TemplateFiller.eval("=a|b stays literal", d)).isEqualTo("a|b stays literal");
        // first non-empty alternative
        assertThat(TemplateFiller.eval("a|b", d)).isEqualTo("B");
        assertThat(TemplateFiller.eval("a|=fallback", d)).isEqualTo("fallback");
        // lookups translate values, * is the default, no match is empty
        assertThat(TemplateFiller.eval("cat[REVOLVER=R;PISTOL=P]", d)).isEqualTo("P");
        assertThat(TemplateFiller.eval("cat[REVOLVER=R]", d)).isEmpty();
        assertThat(TemplateFiller.eval("cat[REVOLVER=R;*=?]", d)).isEqualTo("?");
        assertThat(TemplateFiller.eval("a[*=?]", d)).isEmpty();
        assertThat(TemplateFiller.eval("cat[PISTOL=;*=X]", d)).isEmpty();
        // conditions, with & and !
        assertThat(TemplateFiller.eval("yes ? b", d)).isEqualTo("B");
        assertThat(TemplateFiller.eval("no ? b", d)).isEmpty();
        assertThat(TemplateFiller.eval("nee ? b", d)).isEmpty();
        assertThat(TemplateFiller.eval("yes & no ? b", d)).isEmpty();
        assertThat(TemplateFiller.eval("yes & !no ? =ok", d)).isEqualTo("ok");
        assertThat(TemplateFiller.eval("no ? b|yes ? =second", d)).isEqualTo("second");
        assertThat(TemplateFiller.eval("!yes", d)).isEmpty();
    }

    @Test
    void pageLists() {
        assertThat(TemplateFiller.pages(null)).isEmpty();
        assertThat(TemplateFiller.pages("2")).containsExactly(2);
        assertThat(TemplateFiller.pages("4-6, 2, 4")).containsExactly(2, 4, 5, 6);
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> TemplateFiller.pages("x"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void radioButtonOptionsAreMappedOneByOne() throws Exception {
        byte[] pdf = java.nio.file.Files.readAllBytes(java.nio.file.Path.of("src/main/resources/forms/model4/west-vlaanderen.pdf"));
        var fields = TemplateFiller.fields(pdf);
        assertThat(fields).anyMatch(f -> f.name().equals("Type van het wapen  keuze aankruisen#revolver") && f.type().equals("radio-option"));
        byte[] filled = TemplateFiller.fill(pdf, Map.of("Type van het wapen  keuze aankruisen#pistool", "w.pistol",
                "Type van het wapen  keuze aankruisen#revolver", "w.revolver"), Map.of("w.pistol", "", "w.revolver", "X"), false);
        try (var doc = org.apache.pdfbox.Loader.loadPDF(filled)) {
            assertThat(doc.getDocumentCatalog().getAcroForm().getField("Type van het wapen  keuze aankruisen").getValueAsString())
                    .isEqualTo("revolver");
        }
    }

    @Test
    void repeatPagesInsertsTheWeaponPagesOfEveryCopy() throws Exception {
        byte[] a = pages("A1", "A2", "A3");
        byte[] b = pages("B1", "B2", "B3");
        byte[] c = pages("C1", "C2", "C3");
        byte[] out = TemplateFiller.repeatPages(java.util.List.of(a, b, c), java.util.List.of(2));
        try (var doc = org.apache.pdfbox.Loader.loadPDF(out)) {
            var strip = new org.apache.pdfbox.text.PDFTextStripper();
            StringBuilder order = new StringBuilder();
            for (int i = 1; i <= doc.getNumberOfPages(); i++) {
                strip.setStartPage(i);
                strip.setEndPage(i);
                order.append(strip.getText(doc).trim()).append(' ');
            }
            assertThat(order.toString().trim()).isEqualTo("A1 A2 B2 C2 A3");
        }
    }

    @Test
    void flatFormsGetFieldsAndCheckboxes() throws Exception {
        byte[] flat = pages("Naam: ........", "x");
        byte[] fillable = FillableBuilder.addFields(flat, java.util.List.of(
                new FillableBuilder.FieldSpec("Naam", "text", 1, new float[] {100, 700, 300, 712}, 9f, null),
                new FillableBuilder.FieldSpec("Akkoord", "checkbox", 2, new float[] {100, 700, 108, 708}, null, null)));
        var fields = TemplateFiller.fields(fillable);
        assertThat(fields).extracting(TemplateFiller.FieldInfo::name).containsExactly("Naam", "Akkoord");
        byte[] filled = TemplateFiller.fill(fillable, Map.of("Naam", "n", "Akkoord", "ok"), Map.of("n", "Kuypers", "ok", "X"), false);
        try (var doc = org.apache.pdfbox.Loader.loadPDF(filled)) {
            var form = doc.getDocumentCatalog().getAcroForm();
            assertThat(form.getField("Naam").getValueAsString()).isEqualTo("Kuypers");
            assertThat(((org.apache.pdfbox.pdmodel.interactive.form.PDCheckBox) form.getField("Akkoord")).isChecked()).isTrue();
        }
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> FillableBuilder.addFields(flat, java.util.List.of(
                new FillableBuilder.FieldSpec("X", "text", 9, new float[] {0, 0, 1, 1}, null, null))))
                .hasMessageContaining("page 9");
    }

    /** A plain PDF with one line of text per page. */
    private static byte[] pages(String... texts) throws Exception {
        try (var doc = new org.apache.pdfbox.pdmodel.PDDocument()) {
            var font = new org.apache.pdfbox.pdmodel.font.PDType1Font(org.apache.pdfbox.pdmodel.font.Standard14Fonts.FontName.HELVETICA);
            for (String t : texts) {
                var page = new org.apache.pdfbox.pdmodel.PDPage();
                doc.addPage(page);
                try (var cs = new org.apache.pdfbox.pdmodel.PDPageContentStream(doc, page)) {
                    cs.beginText();
                    cs.setFont(font, 12);
                    cs.newLineAtOffset(72, 720);
                    cs.showText(t);
                    cs.endText();
                }
            }
            var out = new java.io.ByteArrayOutputStream();
            doc.save(out);
            return out.toByteArray();
        }
    }
}
