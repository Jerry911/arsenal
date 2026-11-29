package com.pleysje.it;

import static org.assertj.core.api.Assertions.assertThat;

import com.pleysje.pdf.TestForms;
import java.io.ByteArrayInputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipInputStream;
import org.junit.jupiter.api.Test;

class CommunityAndGdprIntegrationTest extends IntegrationTestBase {

    static List<String> zipEntries(byte[] zip) throws Exception {
        List<String> names = new ArrayList<>();
        try (var in = new ZipInputStream(new ByteArrayInputStream(zip))) {
            for (var e = in.getNextEntry(); e != null; e = in.getNextEntry()) {
                names.add(e.getName());
            }
        }
        return names;
    }

    @Test
    void noticeboardMessagesAndWishlist() throws Exception {
        Client seller = user("Bram");
        Client buyer = user("Celine");
        Client stranger = user("Dries");
        buyer.post("/api/board/wishes", Map.of("keywords", "glock lader", "notifyEmail", false)).ok();

        long listing = seller.post("/api/board/listings", Map.of("category", "PART_FREE", "title", "Glock 17 lader",
                "price", 30, "calibre", "9mm")).ok().json().path("id").asLong();
        long photo = seller.upload("/api/listings/" + listing + "/attachments", "lader.png", TestForms.png()).ok().json().path("id").asLong();
        assertThat(buyer.upload("/api/listings/" + listing + "/attachments", "x.png", TestForms.png()).status).isEqualTo(404);

        var board = buyer.get("/api/board/listings").ok().json();
        var item = board.findParents("id").stream().filter(n -> n.path("id").asLong() == listing).findFirst().orElseThrow();
        assertThat(item.path("seller").asString()).isEqualTo("Bram T.");
        assertThat(item.has("weaponId") && !item.path("weaponId").isNull()).isFalse();
        buyer.get("/api/attachments/" + photo).ok();
        assertThat(buyer.get("/api/notifications").json().path("newWishMatches").asInt()).isEqualTo(1);
        assertThat(buyer.get("/api/board/wishes").json().get(0).path("matches")).hasSize(1);
        buyer.post("/api/board/wishes/seen", null).ok();
        assertThat(buyer.get("/api/notifications").json().path("newWishMatches").asInt()).isZero();

        // messages: about a listing yes, to a stranger no
        buyer.post("/api/messages", Map.of("listingId", listing, "body", "Nog beschikbaar?")).ok();
        assertThat(seller.get("/api/notifications").json().path("unreadMessages").asInt()).isEqualTo(1);
        var thread = seller.get("/api/messages/" + buyer.id).ok().json();
        assertThat(thread.get(0).path("body").asString()).isEqualTo("Nog beschikbaar?");
        assertThat(seller.get("/api/notifications").json().path("unreadMessages").asInt()).isZero();
        seller.post("/api/messages", Map.of("recipientId", buyer.id, "body", "Ja")).ok();
        assertThat(stranger.post("/api/messages", Map.of("recipientId", buyer.id, "body", "spam")).status(403).error())
                .isEqualTo("recipient_not_allowed");
        assertThat(stranger.get("/api/messages").json()).isEmpty();

        // closed listings disappear, also their photos
        seller.put("/api/board/listings/" + listing, Map.of("category", "PART_FREE", "title", "Glock 17 lader", "status", "SOLD")).ok();
        assertThat(buyer.get("/api/board/listings").json().findValues("id").stream().noneMatch(n -> n.asLong() == listing)).isTrue();
        buyer.get("/api/attachments/" + photo).status(404);
        seller.get("/api/attachments/" + photo).ok();
        stranger.delete("/api/board/listings/" + listing).status(404);
    }

    @Test
    void noticeboardCanBeSwitchedOff() throws Exception {
        Client admin = admin();
        Client u = user("Elke");
        try {
            settings(admin, false, true, false);
            assertThat(u.get("/api/board/listings").status(403).error()).isEqualTo("noticeboard_off");
            assertThat(u.get("/api/notifications").json().path("newWishMatches").asInt()).isZero();
        } finally {
            settings(admin, false, true, true);
        }
    }

    @Test
    void exportImportAndDelete() throws Exception {
        Client a = user("Filip");
        completeProfile(a);
        long weapon = a.post("/api/weapons", Map.of("category", "PISTOL", "make", "CZ", "serialNumber", "CZ1")).ok().json().path("id").asLong();
        a.upload("/api/weapons/" + weapon + "/attachments", "f.png", TestForms.png(), "kind", "PHOTO").ok();
        a.post("/api/licences", Map.of("type", "MODEL4", "number", "M4-1", "weaponId", weapon)).ok();
        a.post("/api/log", Map.of("sessionDate", "2026-03-03", "signedBy", "x")).ok();
        a.post("/api/household", Map.of("firstName", "H", "lastName", "M")).ok();
        a.post("/api/board/listings", Map.of("category", "OTHER", "title", "Iets")).ok();

        var exportJson = a.get("/api/me/export").ok();
        assertThat(exportJson.disposition).contains("attachment");
        var data = exportJson.json();
        for (String section : List.of("profile", "weapons", "licences", "household", "shootingLog", "noticeboardListings",
                "attachments", "ammunition")) {
            assertThat(data.has(section)).as(section).isTrue();
        }
        assertThat(data.path("weapons").get(0).path("serialNumber").asString()).isEqualTo("CZ1");

        byte[] zip = a.get("/api/me/export.zip").ok().bytes;
        assertThat(zipEntries(zip)).contains("data.json", "README.txt").anyMatch(n -> n.startsWith("files/"));

        Client b = user("Greet");
        var result = b.upload("/api/me/import", "export.zip", zip).ok().json();
        assertThat(result.path("weapons").asInt()).isEqualTo(1);
        assertThat(result.path("files").asInt()).isEqualTo(1);
        var bWeapon = b.get("/api/weapons").json().get(0);
        assertThat(bWeapon.path("photoId").isNull()).isFalse();
        assertThat(b.get("/api/licences").json().get(0).path("weaponId").asLong()).isEqualTo(bWeapon.path("id").asLong());
        assertThat(b.get("/api/me").json().path("profile").path("nationalNumber").asString()).isEqualTo("85.04.12-123.69");
        assertThat(b.upload("/api/me/import", "x.zip", TestForms.png()).status).isIn(400, 500);

        assertThat(a.send("DELETE", "/api/me", Map.of("password", "wrong-password")).status(400).error()).isEqualTo("wrong_password");
        a.send("DELETE", "/api/me", Map.of("password", PASSWORD)).ok();
        a.get("/api/weapons").status(401);
        new Client().post("/api/auth/login", Map.of("email", a.email, "password", PASSWORD)).status(401);
        assertThat(b.get("/api/board/listings").json().findValues("title").stream().noneMatch(n -> n.asString().equals("Iets"))).isTrue();
    }

    @Test
    void backupOfAnInMemoryDatabaseIsRefusedClearly() throws Exception {
        assertThat(admin().get("/api/admin/backup").status(409).error()).isEqualTo("backup_memory_db");
        user("Hans").get("/api/admin/backup").status(403);
    }

    @Test
    void practiceExamIsPublic() throws Exception {
        Client anonymous = new Client();
        var banks = anonymous.get("/api/public/exam/banks").ok().json();
        assertThat(banks.findValues("id").stream().map(n -> n.asString())).contains("fros-2022-nl");
        var bank = anonymous.get("/api/public/exam/banks/fros-2022-nl").ok().json();
        assertThat(bank.path("questions")).hasSize(196);
        assertThat(bank.path("exam").path("passMark").asInt()).isEqualTo(9);
        anonymous.get("/api/public/exam/banks/nope").status(404);
        anonymous.get("/api/weapons").status(401);
    }

    @Test
    void spaRoutesServeTheApp() throws Exception {
        Client c = new Client();
        for (String path : List.of("/", "/weapons", "/admin/templates", "/exam")) {
            var r = c.get(path);
            assertThat(r.status).as(path).isEqualTo(200);
        }
        assertThat(c.get("/actuator/health").ok().text()).contains("UP");
        c.get("/api/does-not-exist").status(401);
    }
}
