package com.pleysje.it;

import static org.assertj.core.api.Assertions.assertThat;

import com.pleysje.pdf.TestForms;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;

class FormsIntegrationTest extends IntegrationTestBase {

    static final Map<String, Object> GLOCK = Map.of("category", "PISTOL", "actionType", "SEMI_AUTOMATIC", "make", "Glock",
            "model", "17", "calibre", "9x19", "serialNumber", "ABC", "saveToInventory", true);

    static String text(byte[] pdf) throws Exception {
        try (var doc = Loader.loadPDF(pdf)) {
            return new PDFTextStripper().getText(doc);
        }
    }

    static int pages(byte[] pdf) throws Exception {
        try (var doc = Loader.loadPDF(pdf)) {
            return doc.getNumberOfPages();
        }
    }

    @Test
    void model4WithCohabitantAndSignature() throws Exception {
        Client u = user("Paul");
        completeProfile(u);
        String png = "data:image/png;base64," + Base64.getEncoder().encodeToString(TestForms.png());
        u.put("/api/me/signature", Map.of("dataUrl", png)).ok();
        long maria = u.post("/api/household", Map.of("firstName", "Maria", "lastName", "Peeters", "birthDate", "1988-01-01"))
                .ok().json().path("id").asLong();
        var r = u.post("/api/model4/requests", Map.of("province", "LIMBURG", "reason", "SPORT_SHOOTING", "weapons", List.of(GLOCK),
                "seller", Map.of("type", "DEALER", "name", "Wapenhandel"), "attachments", List.of("ID_COPY"),
                "cohabitantIds", List.of(maria, 999999), "signApplicant", true, "builtInLayout", true)).ok().json();
        assertThat(r.path("payload").path("cohabitantIds")).hasSize(1); // foreign/unknown ids are dropped
        var pdf = u.get("/api/model4/requests/" + r.path("id").asLong() + "/pdf").ok();
        assertThat(pdf.contentType).isEqualTo("application/pdf");
        String text = text(pdf.bytes);
        assertThat(text).contains("MODEL 4", "Kuypers", "Glock - 17", "De Gouverneur van de provincie Limburg", "MEDEBEWONER",
                "Maria Peeters");
        assertThat(pages(pdf.bytes)).isEqualTo(3);
        // saveToInventory added the Glock as "applied"
        assertThat(u.get("/api/weapons").json().get(0).path("status").asString()).isEqualTo("APPLIED");
        // others cannot read it
        user("Quinten").get("/api/model4/requests/" + r.path("id").asLong() + "/pdf").status(404);
        // status flow
        u.send("PATCH", "/api/model4/requests/" + r.path("id").asLong() + "/status", Map.of("status", "SUBMITTED")).ok();
        assertThat(u.get("/api/model4/requests").json().get(0).path("status").asString()).isEqualTo("SUBMITTED");
    }

    @Test
    void brusselsFormIsInTheApplicantsLanguage() throws Exception {
        Client u = user("Rachid");
        completeProfile(u);
        var r = u.post("/api/model4/requests", Map.of("province", "BRUSSELS", "language", "fr", "reason", "HUNTING",
                "weapons", List.of(GLOCK), "seller", Map.of("type", "PRIVATE"), "attachments", List.of())).ok().json();
        assertThat(text(u.get("/api/model4/requests/" + r.path("id").asLong() + "/pdf").ok().bytes))
                .contains("MODÈLE 4", "Haut Fonctionnaire", "Chasse et gestion de la faune");
    }

    @Test
    void model9UpdatesTheInventory() throws Exception {
        Client u = user("Sofie");
        completeProfile(u);
        long tikka = u.post("/api/weapons", Map.of("category", "RIFLE", "make", "Tikka", "model", "T3x")).ok().json().path("id").asLong();
        var r = u.post("/api/forms/MODEL9/requests", Map.of("province", "OOST_VLAANDEREN", "role", "TRANSFEROR",
                "otherParty", Map.of("lastName", "Wouters", "firstName", "Els"), "acquirerLicenceType", "SPORT_SHOOTER_LICENCE",
                "acquirerLicenceNumber", "VSL-77", "weapons", List.of(Map.of("weaponId", tikka, "category", "RIFLE", "make", "Tikka",
                        "model", "T3x")), "transferDate", "2026-11-29", "updateInventory", true)).ok().json();
        var w = u.get("/api/weapons/" + tikka).json();
        assertThat(w.path("status").asString()).isEqualTo("DISPOSED");
        assertThat(w.path("disposedTo").asString()).isEqualTo("Els Wouters");
        byte[] pdf = u.get("/api/forms/requests/" + r.path("id").asLong() + "/pdf").ok().bytes;
        assertThat(pages(pdf)).isEqualTo(3);
        assertThat(text(pdf)).contains("MODEL 9", "Wouters Els", "VSL-77", "Tikka - T3x");
        assertThat(u.get("/api/forms/MODEL9/requests").json()).hasSize(1);
        assertThat(u.get("/api/model4/requests").json()).isEmpty();

        // acquirer side adds the weapon
        u.post("/api/forms/MODEL9/requests", Map.of("province", "OOST_VLAANDEREN", "role", "ACQUIRER",
                "otherParty", Map.of("lastName", "Janssens"), "acquirerLicenceType", "HUNTING_PERMIT",
                "weapons", List.of(Map.of("category", "SHOTGUN", "make", "Browning")), "updateInventory", true)).ok();
        assertThat(u.get("/api/weapons").json().findValuesAsString("make")).contains("Browning");
    }

    @Test
    void europeanFirearmsPass() throws Exception {
        Client u = user("Tom");
        completeProfile(u);
        var r = u.post("/api/forms/EFP/requests", Map.of("province", "ANTWERPEN", "requestType", "RENEWAL", "passNumber", "EFP-1",
                "add", List.of(GLOCK), "remove", List.of(), "attachments", List.of("PHOTO"))).ok().json();
        assertThat(text(u.get("/api/forms/requests/" + r.path("id").asLong() + "/pdf").ok().bytes))
                .contains("EUROPESE VUURWAPENPAS", "EFP-1", "Verlenging");
        u.delete("/api/forms/requests/" + r.path("id").asLong()).status(204);
        assertThat(u.get("/api/forms/EFP/requests").json()).isEmpty();
    }

    @Test
    void officialProvinceTemplatePerFormType() throws Exception {
        Client admin = admin();
        user("X").get("/api/admin/templates").status(403);
        var t = admin.upload("/api/admin/templates/WEST_VLAANDEREN/pdf?form=MODEL4", "officieel.pdf", TestForms.fillableForm()).ok().json();
        assertThat(t.path("fields")).hasSizeGreaterThan(5);
        assertThat(t.path("mapping").path("Voornaam").asString()).isEqualTo("applicant.firstName");
        assertThat(admin.upload("/api/admin/templates/WEST_VLAANDEREN/pdf?form=MODEL4", "geen-velden.pdf",
                pdfWithoutFields()).status(400).error()).isEqualTo("pdf_no_fields");
        admin.put("/api/admin/templates/WEST_VLAANDEREN?form=MODEL4", Map.of("mapping", Map.of("Naam", "applicant.lastName",
                "Reden sportschieten", "reason.is.SPORT_SHOOTING", "Gemeente", "=Brugge"), "authorityAddress", "Burg 1\n8000 Brugge")).ok();
        var test = admin.get("/api/admin/templates/WEST_VLAANDEREN/test?form=MODEL4").ok();
        try (var doc = Loader.loadPDF(test.bytes)) {
            assertThat(doc.getDocumentCatalog().getAcroForm().getField("Naam").getValueAsString()).isEqualTo("Kuypers");
        }
        // only Model 4 has the template, not Model 9
        assertThat(admin.get("/api/admin/templates?form=MODEL9").json().findValues("fileName").stream()
                .noneMatch(n -> n.isString())).isTrue();

        Client u = user("Ulla");
        completeProfile(u);
        var r = u.post("/api/model4/requests", Map.of("province", "WEST_VLAANDEREN", "reason", "SPORT_SHOOTING",
                "weapons", List.of(GLOCK), "seller", Map.of("type", "DEALER"), "attachments", List.of())).ok().json();
        var pdf = u.get("/api/model4/requests/" + r.path("id").asLong() + "/pdf").ok();
        assertThat(pdf.response.headers().firstValue("X-Arsenal-Official-Template")).contains("true");
        try (var doc = Loader.loadPDF(pdf.bytes)) {
            var form = doc.getDocumentCatalog().getAcroForm();
            assertThat(form.getField("Naam").getValueAsString()).isEqualTo("Kuypers");
            assertThat(form.getField("Gemeente").getValueAsString()).isEqualTo("Brugge");
        }
        var builtIn = u.get("/api/model4/requests/" + r.path("id").asLong() + "/pdf?builtIn=true").ok();
        assertThat(builtIn.response.headers().firstValue("X-Arsenal-Official-Template")).contains("false");
        assertThat(text(builtIn.bytes)).contains("Burg 1", "8000 Brugge");

        var exported = admin.get("/api/admin/templates/WEST_VLAANDEREN/mapping.json?form=MODEL4").ok().json();
        assertThat(exported.path("format").asString()).isEqualTo("arsenal-mapping-v1");
        // removing the PDF means "use the built-in layout", also after a restart
        var removed = admin.delete("/api/admin/templates/WEST_VLAANDEREN/pdf?form=MODEL4").ok().json();
        assertThat(removed.path("bundled").asBoolean()).isFalse();
        assertThat(removed.path("customised").asBoolean()).isTrue();
        // and the official form that ships with Arsenal can always be restored
        var reset = admin.post("/api/admin/templates/WEST_VLAANDEREN/reset?form=MODEL4", Map.of()).ok().json();
        assertThat(reset.path("bundled").asBoolean()).isTrue();
        assertThat(reset.path("customised").asBoolean()).isFalse();
        assertThat(reset.path("mapping").path("RR-nummer").asString()).isEqualTo("applicant.nationalNumber");
    }

    @Test
    void theFlemishProvincesHaveTheirOfficialFormReadyToUse() throws Exception {
        Client admin = admin();
        var list = admin.get("/api/admin/templates?form=MODEL4").json();
        List<String> bundled = new java.util.ArrayList<>();
        for (var t : list) {
            if (t.path("bundled").asBoolean()) {
                bundled.add(t.path("province").asString());
            }
            assertThat(t.path("bundledAvailable").asBoolean()).isEqualTo(List.of("ANTWERPEN", "LIMBURG", "OOST_VLAANDEREN",
                    "VLAAMS_BRABANT", "WEST_VLAANDEREN").contains(t.path("province").asString()));
        }
        assertThat(bundled).contains("ANTWERPEN", "LIMBURG", "OOST_VLAANDEREN", "VLAAMS_BRABANT");
        var antwerpen = admin.get("/api/admin/templates/ANTWERPEN?form=MODEL4").json();
        assertThat(antwerpen.path("weaponsPerForm").asInt()).isEqualTo(1);
        assertThat(antwerpen.path("mapping").path("Text1").asString()).isEqualTo("applicant.lastName");

        Client u = user("Vera");
        completeProfile(u);
        u.post("/api/weapons", Map.of("category", "REVOLVER", "make", "Smith & Wesson", "model", "686", "calibre", ".357",
                "status", "OWNED")).ok();
        var tikka = Map.of("category", "RIFLE", "actionType", "BOLT_ACTION", "make", "Tikka", "model", "T3x", "calibre", ".308 Win",
                "serialNumber", "TK-2");
        var r = u.post("/api/model4/requests", Map.of("province", "ANTWERPEN", "reason", "SPORT_SHOOTING",
                "weapons", List.of(GLOCK, tikka), "seller", Map.of("type", "DEALER", "name", "Wapens Peeters"),
                "attachments", List.of())).ok().json();
        var pdf = u.get("/api/model4/requests/" + r.path("id").asLong() + "/pdf").ok();
        assertThat(pdf.response.headers().firstValue("X-Arsenal-Official-Template")).contains("true");
        // one weapon per form: pages 1-2 are repeated for the second weapon (7 + 2 pages)
        assertThat(pages(pdf.bytes)).isEqualTo(9);
        assertThat(text(pdf.bytes)).contains("Kuypers", "Glock", "Tikka", "TK-2", "Wapens Peeters", "Smith & Wesson");

        // an administrator's mapping change is kept (and marked) ...
        var changed = admin.put("/api/admin/templates/ANTWERPEN?form=MODEL4", Map.of("mapping",
                Map.of("Text1", "applicant.fullName"), "weaponsPerForm", 1, "weaponPages", "1-2")).ok().json();
        assertThat(changed.path("customised").asBoolean()).isTrue();
        assertThat(admin.put("/api/admin/templates/ANTWERPEN?form=MODEL4", Map.of("weaponPages", "a-b"))
                .status(400).error()).isEqualTo("pages_invalid");
        // ... until it is reset
        assertThat(admin.post("/api/admin/templates/ANTWERPEN/reset?form=MODEL4", Map.of()).ok().json()
                .path("mapping").path("Text1").asString()).isEqualTo("applicant.lastName");
        admin.post("/api/admin/templates/BRUSSELS/reset?form=MODEL4", Map.of()).status(404);
    }

    static byte[] pdfWithoutFields() throws Exception {
        try (var doc = new org.apache.pdfbox.pdmodel.PDDocument()) {
            doc.addPage(new org.apache.pdfbox.pdmodel.PDPage());
            var out = new java.io.ByteArrayOutputStream();
            doc.save(out);
            return out.toByteArray();
        }
    }
}
