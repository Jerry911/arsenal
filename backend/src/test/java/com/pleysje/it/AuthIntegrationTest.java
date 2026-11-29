package com.pleysje.it;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Map;
import org.junit.jupiter.api.Test;

class AuthIntegrationTest extends IntegrationTestBase {

    @Test
    void registerLoginLogout() throws Exception {
        Client u = user("Anna");
        assertThat(u.get("/api/auth/me").ok().json().path("email").asString()).isEqualTo(u.email);
        u.post("/api/auth/logout", null).ok();
        u.get("/api/auth/me").status(401);
        u.post("/api/auth/login", Map.of("email", u.email.toUpperCase(), "password", PASSWORD)).ok();
        u.get("/api/weapons").ok();
    }

    @Test
    void wrongPasswordAndLockout() throws Exception {
        Client u = user("Bert");
        Client other = new Client();
        for (int i = 0; i < 5; i++) {
            assertThat(other.post("/api/auth/login", Map.of("email", u.email, "password", "wrong-password")).status(401).error())
                    .isEqualTo("bad_credentials");
        }
        assertThat(other.post("/api/auth/login", Map.of("email", u.email, "password", PASSWORD)).status(429).error())
                .isEqualTo("locked");
    }

    @Test
    void registrationRules() throws Exception {
        admin();
        Client c = new Client();
        assertThat(c.post("/api/auth/register", Map.of("email", "p@it.example", "password", PASSWORD, "firstName", "P",
                "lastName", "Q", "acceptPrivacy", false)).status(400).error()).isEqualTo("privacy_required");
        assertThat(c.post("/api/auth/register", Map.of("email", "p@it.example", "password", "short", "firstName", "P",
                "lastName", "Q", "acceptPrivacy", true)).status(400).error()).isEqualTo("validation");
        Client u = user("Carla");
        assertThat(c.post("/api/auth/register", Map.of("email", u.email, "password", PASSWORD, "firstName", "P",
                "lastName", "Q", "acceptPrivacy", true)).status(400).error()).isEqualTo("email_taken");
    }

    @Test
    void closedRegistration() throws Exception {
        Client admin = admin();
        try {
            settings(admin, false, false, true);
            assertThat(new Client().post("/api/auth/register", Map.of("email", "closed@it.example", "password", PASSWORD,
                    "firstName", "C", "lastName", "D", "acceptPrivacy", true)).status(403).error()).isEqualTo("registration_closed");
        } finally {
            settings(admin, false, true, true);
        }
    }

    @Test
    void csrfIsRequiredForWrites() throws Exception {
        admin();
        var r = HttpClient.newHttpClient().send(HttpRequest.newBuilder(uri("/api/auth/login"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString("{\"email\":\"x@y.be\",\"password\":\"x\"}")).build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(r.statusCode()).isEqualTo(403);
    }

    @Test
    void sessionCookieIsHttpOnlyAndSecurityHeadersAreSet() throws Exception {
        Client u = user("Dirk");
        var r = u.post("/api/auth/login", Map.of("email", u.email, "password", PASSWORD)).ok().response;
        assertThat(r.headers().allValues("Set-Cookie")).anySatisfy(c -> assertThat(c).startsWith("ARSENAL_SESSION").contains("HttpOnly"));
        var page = u.get("/").response;
        assertThat(page.headers().firstValue("Content-Security-Policy")).hasValueSatisfying(v -> assertThat(v).contains("default-src 'self'"));
        assertThat(page.headers().firstValue("X-Content-Type-Options")).contains("nosniff");
    }

    @Test
    void blockedOrDemotedUsersLoseAccessImmediately() throws Exception {
        Client admin = admin();
        Client u = user("Eva");
        admin.send("PATCH", "/api/admin/users/" + u.id, Map.of("role", "ADMIN")).ok();
        u.get("/api/admin/users").ok();
        admin.send("PATCH", "/api/admin/users/" + u.id, Map.of("role", "USER")).ok();
        u.get("/api/admin/users").status(403);
        admin.send("PATCH", "/api/admin/users/" + u.id, Map.of("enabled", false)).ok();
        u.get("/api/weapons").status(401);
        assertThat(new Client().post("/api/auth/login", Map.of("email", u.email, "password", PASSWORD)).status(401).error())
                .isEqualTo("account_disabled");
    }

    @Test
    void adminCreatesUserWithTemporaryPasswordWhoMustAcceptPrivacy() throws Exception {
        Client admin = admin();
        var r = admin.post("/api/admin/users", Map.of("email", "new.member@it.example", "firstName", "New", "lastName", "Member",
                "role", "STAFF")).ok().json();
        String temp = r.path("temporaryPassword").asString();
        assertThat(temp).hasSize(14);
        Client m = new Client();
        var me = m.post("/api/auth/login", Map.of("email", "new.member@it.example", "password", temp)).ok().json();
        assertThat(me.path("privacyAccepted").asBoolean()).isFalse();
        m.post("/api/me/privacy-consent", null).ok();
        assertThat(m.get("/api/auth/me").json().path("privacyAccepted").asBoolean()).isTrue();
        String reset = admin.post("/api/admin/users/" + me.path("id").asLong() + "/reset-password", null).ok().json()
                .path("temporaryPassword").asString();
        new Client().post("/api/auth/login", Map.of("email", "new.member@it.example", "password", reset)).ok();
    }

    @Test
    void lastAdminIsProtected() throws Exception {
        Client admin = admin();
        assertThat(admin.send("PATCH", "/api/admin/users/" + admin.id, Map.of("role", "USER")).status(409).error())
                .isEqualTo("last_admin");
        assertThat(admin.send("DELETE", "/api/me", Map.of("password", PASSWORD)).status(409).error()).isEqualTo("last_admin");
        assertThat(admin.delete("/api/admin/users/" + admin.id).status(400).error()).isEqualTo("self_delete");
    }
}
