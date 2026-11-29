package com.pleysje.it;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.TestPropertySource;

/** Own database, so the installation is really fresh. */
@TestPropertySource(properties = "spring.datasource.url=jdbc:h2:mem:setup-it;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1")
class SetupIntegrationTest extends IntegrationTestBase {

    @Test
    void firstRunSetupWithTheKey() throws Exception {
        Client c = new Client();
        assertThat(c.get("/api/public/info").json().path("setupRequired").asBoolean()).isTrue();

        assertThat(c.post("/api/setup", Map.of("setupKey", "WRONG-KEY-123456", "email", "a@b.be", "password", PASSWORD,
                "firstName", "A", "lastName", "B")).status(403).error()).isEqualTo("setup_key_invalid");
        // key is accepted case-insensitive and with or without dashes
        c.post("/api/setup", Map.of("setupKey", SETUP_KEY.toLowerCase().replace("-", ""), "email", "first@admin.example",
                "password", PASSWORD, "firstName", "First", "lastName", "Admin", "rangeMode", true, "rangeName", "Club X")).ok();

        var info = c.get("/api/public/info").json();
        assertThat(info.path("setupRequired").asBoolean()).isFalse();
        assertThat(info.path("rangeMode").asBoolean()).isTrue();
        assertThat(info.path("rangeName").asString()).isEqualTo("Club X");

        // a second setup is refused, even with the right key
        assertThat(c.post("/api/setup", Map.of("setupKey", SETUP_KEY, "email", "x@y.be", "password", PASSWORD,
                "firstName", "X", "lastName", "Y")).status(409).error()).isEqualTo("setup_done");

        var me = c.post("/api/auth/login", Map.of("email", "first@admin.example", "password", PASSWORD)).ok().json();
        assertThat(me.path("role").asString()).isEqualTo("ADMIN");
    }
}
