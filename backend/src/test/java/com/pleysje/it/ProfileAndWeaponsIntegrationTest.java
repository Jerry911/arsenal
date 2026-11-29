package com.pleysje.it;

import static org.assertj.core.api.Assertions.assertThat;

import com.pleysje.pdf.TestForms;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ProfileAndWeaponsIntegrationTest extends IntegrationTestBase {

    @Test
    void profileValidationAndProvinceFromPostalCode() throws Exception {
        Client u = user("Frank");
        assertThat(u.put("/api/me", Map.of("email", u.email, "firstName", "F", "lastName", "K", "nationalNumber", "85041212345",
                "language", "nl")).status(400).error()).isEqualTo("national_number_invalid");
        completeProfile(u);
        var p = u.get("/api/me").ok().json();
        assertThat(p.path("profile").path("nationalNumber").asString()).isEqualTo("85.04.12-123.69");
        assertThat(p.path("profile").path("province").asString()).isEqualTo("OOST_VLAANDEREN");
        assertThat(p.path("missingForModel4")).isEmpty();
    }

    @Test
    void passwordChange() throws Exception {
        Client u = user("Gert");
        assertThat(u.post("/api/me/password", Map.of("currentPassword", "nope-nope-nope", "newPassword", "NewPassword123"))
                .status(400).error()).isEqualTo("wrong_password");
        u.post("/api/me/password", Map.of("currentPassword", PASSWORD, "newPassword", "NewPassword123")).ok();
        new Client().post("/api/auth/login", Map.of("email", u.email, "password", "NewPassword123")).ok();
    }

    @Test
    void signatures() throws Exception {
        Client u = user("Hilde");
        u.get("/api/me/signature").status(204);
        String png = "data:image/png;base64," + Base64.getEncoder().encodeToString(TestForms.png());
        u.put("/api/me/signature", Map.of("dataUrl", png)).ok();
        var r = u.get("/api/me/signature").ok();
        assertThat(r.contentType).isEqualTo("image/png");
        assertThat(u.put("/api/me/signature", Map.of("dataUrl", "data:text/html;base64,PGI+")).status(400).error())
                .isEqualTo("signature_invalid");
        var m = u.post("/api/household", Map.of("firstName", "Maria", "lastName", "K", "birthDate", "2015-01-01")).ok().json();
        assertThat(m.path("adult").asBoolean()).isFalse();
        u.put("/api/household/" + m.path("id").asLong() + "/signature", Map.of("dataUrl", png)).ok();
        assertThat(user("Other").get("/api/household/" + m.path("id").asLong() + "/signature").status).isEqualTo(404);
    }

    @Test
    void weaponCrudIsPrivate() throws Exception {
        Client a = user("Ivo");
        Client b = user("Jan");
        var w = a.post("/api/weapons", Map.of("category", "PISTOL", "make", "Walther", "model", "Q5", "serialNumber", "WQ5",
                "classification", "EU_B", "foldingStock", false, "purchasePrice", 899.5)).ok().json();
        long id = w.path("id").asLong();
        assertThat(w.path("purchasePrice").asDouble()).isEqualTo(899.5);
        assertThat(b.get("/api/weapons").json()).isEmpty();
        b.get("/api/weapons/" + id).status(404);
        b.put("/api/weapons/" + id, Map.of("category", "PISTOL", "make", "Hacked")).status(404);
        b.delete("/api/weapons/" + id).status(404);
        a.put("/api/weapons/" + id, Map.of("category", "PISTOL", "make", "Walther", "model", "Q5 Match", "status", "DISPOSED",
                "disposedTo", "Wapenhandel")).ok();
        assertThat(a.get("/api/weapons/" + id).json().path("status").asString()).isEqualTo("DISPOSED");
        assertThat(a.post("/api/weapons", Map.of("category", "PISTOL", "make", "")).status(400).error()).isEqualTo("validation");
        a.delete("/api/weapons/" + id).status(204);
    }

    @Test
    void importFromCsv() throws Exception {
        Client u = user("Kris");
        String csv = "Merk;Model;Kaliber;Serienummer;Soort\nGlock;19;9x19;G19;pistool\nTikka;T3x;.308;T3;geweer grendel\n";
        var preview = u.upload("/api/weapons/import/preview", "lijst.csv", csv.getBytes(StandardCharsets.UTF_8)).ok().json();
        assertThat(preview.path("weapons")).hasSize(2);
        assertThat(u.get("/api/weapons").json()).isEmpty();
        u.post("/api/weapons/import", preview.path("weapons")).ok();
        assertThat(u.get("/api/weapons").json()).hasSize(2);
    }

    @Test
    void photosDocumentsAndLinks() throws Exception {
        Client a = user("Lien");
        Client b = user("Mark");
        long weapon = a.post("/api/weapons", Map.of("category", "RIFLE", "make", "Tikka")).ok().json().path("id").asLong();
        byte[] png = TestForms.png();
        long photo = a.upload("/api/weapons/" + weapon + "/attachments", "foto.png", png, "kind", "PHOTO").ok().json().path("id").asLong();
        a.upload("/api/weapons/" + weapon + "/attachments", "factuur.pdf", TestForms.fillableForm(), "kind", "DOCUMENT").ok();
        assertThat(a.upload("/api/weapons/" + weapon + "/attachments", "evil.html",
                "<html><script>alert(1)</script></html>".getBytes(StandardCharsets.UTF_8)).status(400).error()).isEqualTo("file_type");
        assertThat(a.upload("/api/weapons/" + weapon + "/attachments", "doc.pdf", TestForms.fillableForm(), "kind", "PHOTO")
                .status(400).error()).isEqualTo("file_type");
        a.post("/api/weapons/" + weapon + "/links", Map.of("title", "Polis", "url", "https://example.org/p")).ok();
        assertThat(a.post("/api/weapons/" + weapon + "/links", Map.of("url", "javascript:alert(1)")).status(400).error())
                .isEqualTo("url_invalid");

        var list = a.get("/api/weapons/" + weapon + "/attachments").ok().json();
        assertThat(list).hasSize(3);
        var content = a.get("/api/attachments/" + photo).ok();
        assertThat(content.contentType).isEqualTo("image/png");
        assertThat(content.bytes).isEqualTo(png);
        assertThat(content.response.headers().firstValue("X-Content-Type-Options")).contains("nosniff");
        assertThat(a.get("/api/weapons").json().get(0).path("photoId").asLong()).isEqualTo(photo);

        b.get("/api/attachments/" + photo).status(404);
        b.get("/api/weapons/" + weapon + "/attachments").status(404);
        b.delete("/api/attachments/" + photo).status(404);

        for (int i = 0; i < 11; i++) {
            a.upload("/api/weapons/" + weapon + "/attachments", "f" + i + ".png", png, "kind", "PHOTO").ok();
        }
        assertThat(a.upload("/api/weapons/" + weapon + "/attachments", "13.png", png, "kind", "PHOTO").status(400).error())
                .isEqualTo("too_many_photos");
        a.delete("/api/attachments/" + photo).status(204);
        a.upload("/api/weapons/" + weapon + "/attachments", "again.png", png, "kind", "PHOTO").ok();
    }

    @Test
    void licencesWithCategoriesAndDocuments() throws Exception {
        Client u = user("Nina");
        var l = u.post("/api/licences", Map.of("type", "SPORT_SHOOTER_LICENCE", "number", "VSL-1", "expiresOn", "2030-01-01",
                "categories", "d,b")).ok().json();
        assertThat(l.path("categories").asString()).isEqualTo("B,D");
        u.upload("/api/licences/" + l.path("id").asLong() + "/attachments", "scan.pdf", TestForms.fillableForm()).ok();
        assertThat(u.get("/api/licences").json().get(0).path("number").asString()).isEqualTo("VSL-1");
        Client other = user("Olaf");
        long otherWeapon = other.post("/api/weapons", Map.of("category", "PISTOL", "make", "X")).ok().json().path("id").asLong();
        assertThat(u.post("/api/licences", Map.of("type", "MODEL4", "weaponId", otherWeapon)).status(400).error())
                .isEqualTo("weapon_invalid");
        assertThat(u.get("/api/dashboard").ok().json().path("licences").asInt()).isEqualTo(1);
        assertThat(List.of("VALID", "EXPIRING")).contains(u.get("/api/licences").json().get(0).path("state").asString());
    }
}
