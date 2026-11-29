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
}
