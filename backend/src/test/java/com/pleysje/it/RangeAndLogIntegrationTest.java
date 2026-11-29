package com.pleysje.it;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class RangeAndLogIntegrationTest extends IntegrationTestBase {

    @AfterEach
    void rangeModeOff() throws Exception {
        settings(admin(), false, true, true);
    }

    @Test
    void rangeModeOffBlocksCheckIn() throws Exception {
        settings(admin(), false, true, true);
        assertThat(user("Vera").post("/api/range/check-in", null).status(403).error()).isEqualTo("range_mode_off");
    }

    @Test
    void checkInsFeedTheShootingLog() throws Exception {
        Client admin = admin();
        settings(admin, true, true, true);
        Client member = user("Wim");
        member.post("/api/licences", Map.of("type", "SPORT_SHOOTER_LICENCE", "number", "VSL-5", "issuedOn", "2024-01-15",
                "expiresOn", "2030-01-15", "categories", "B")).ok();

        // self check-in: logged but not signed
        member.post("/api/range/check-in", Map.of("lane", "4")).ok();
        assertThat(member.post("/api/range/check-in", null).status(409).error()).isEqualTo("already_checked_in");
        var log = member.get("/api/log").ok().json();
        assertThat(log).hasSize(1);
        assertThat(log.get(0).path("signedBy").isMissingNode() || log.get(0).path("signedBy").isNull()).isTrue();
        assertThat(member.get("/api/log/summary").json().path("unsigned").asInt()).isEqualTo(1);

        // staff sees the member, the licence, and signs the visit at check-out
        var present = admin.get("/api/range/staff/present").ok().json();
        long visit = present.findValues("userId").stream().filter(n -> n.asLong() == member.id).findFirst()
                .map(n -> present.get(0).path("id").asLong()).orElseThrow();
        var members = admin.get("/api/range/staff/members?q=Wim").ok().json();
        assertThat(members.get(0).path("validLicence").asBoolean()).isTrue();
        assertThat(members.get(0).has("nationalNumber")).isFalse();
        admin.post("/api/range/staff/visits/" + visit + "/check-out", null).ok();
        var signed = member.get("/api/log").json().get(0);
        assertThat(signed.path("signedBy").asString()).contains("Ad Min").contains("IT Range");
        // the shooter cannot change a range signature
        member.put("/api/log/" + signed.path("id").asLong(), Map.of("sessionDate", signed.path("sessionDate").asString(),
                "signedBy", "Myself", "category", "B")).ok();
        assertThat(member.get("/api/log").json().get(0).path("signedBy").asString()).contains("Ad Min");

        // staff check-in is signed immediately; register export
        admin.post("/api/range/staff/members/" + member.id + "/check-in", Map.of("lane", "2")).ok();
        admin.post("/api/range/staff/members/" + member.id + "/check-out", null).ok();
        String today = LocalDate.now().toString();
        var csv = admin.get("/api/range/staff/register.csv?from=" + today + "&to=" + today).ok();
        assertThat(csv.text()).contains("Wim", "VSL-5");
        // e-mail without SMTP reports it
        var mail = admin.post("/api/range/staff/email", Map.of("audience", "ALL", "subject", "Test", "body", "Hallo")).ok().json();
        assertThat(mail.path("mailEnabled").asBoolean()).isFalse();
        assertThat(mail.path("recipients").asInt()).isGreaterThanOrEqualTo(1);
        // ordinary users are not staff
        member.get("/api/range/staff/members").status(403);
    }

    @Test
    void membersWithoutConsentAreInvisible() throws Exception {
        Client admin = admin();
        settings(admin, true, true, true);
        Client m = user("Xavier");
        m.post("/api/me/range-consent", Map.of("accepted", false)).ok();
        assertThat(admin.get("/api/range/staff/members?q=Xavier").json()).isEmpty();
        assertThat(m.post("/api/range/check-in", null).status(409).error()).isEqualTo("range_consent_missing");
    }

    @Test
    void manualLogWithAmmunition() throws Exception {
        Client u = user("Yves");
        long ammo = u.post("/api/ammo", Map.of("kind", "FACTORY", "calibre", "9x19", "quantity", 500)).ok().json().path("id").asLong();
        u.post("/api/log", Map.of("sessionDate", "2026-05-01", "category", "b", "club", "Club", "signedBy", "J", "rounds", 120,
                "ammoId", ammo)).ok();
        assertThat(u.get("/api/ammo").json().get(0).path("quantity").asInt()).isEqualTo(380);
        assertThat(u.get("/api/log").json().get(0).path("category").asString()).isEqualTo("B");
        assertThat(u.post("/api/log", Map.of("sessionDate", "2026-05-02", "category", "Z")).status(400).error())
                .isEqualTo("category_invalid");
        user("Zoe").delete("/api/log/" + u.get("/api/log").json().get(0).path("id").asLong()).status(404);
    }

    @Test
    void reloadingBatchUsesComponents() throws Exception {
        Client u = user("Arne");
        long powder = u.post("/api/reloading/components", Map.of("type", "POWDER", "name", "N320", "quantity", 1, "unit", "lb"))
                .ok().json().path("id").asLong();
        long primer = u.post("/api/reloading/components", Map.of("type", "PRIMER", "name", "CCI 500", "quantity", 100))
                .ok().json().path("id").asLong();
        long recipe = u.post("/api/reloading/recipes", Map.of("name", "Test", "calibre", "9x19", "chargeGr", 4.0))
                .ok().json().path("id").asLong();
        var batch = u.post("/api/reloading/batches", Map.of("recipeId", recipe, "quantity", 50, "powderId", powder,
                "primerId", primer)).ok().json();
        assertThat(batch.path("kind").asString()).isEqualTo("RELOAD");
        assertThat(batch.path("chargeGr").asDouble()).isEqualTo(4.0);
        var comps = u.get("/api/reloading/components").json();
        // 50 x 4 gr = 200 gr = 0.028571 lb
        assertThat(comps.findValues("quantity").stream().map(n -> n.asDouble()).toList()).contains(50.0, 0.97);
        u.post("/api/ammo/" + batch.path("id").asLong() + "/consume", Map.of("rounds", 70)).ok();
        assertThat(u.get("/api/ammo").json().get(0).path("quantity").asInt()).isZero();
    }
}
