package com.pleysje.it;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayInputStream;
import java.util.zip.ZipInputStream;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.TestPropertySource;

/** Backup needs a file database, like a real installation. */
@TestPropertySource(properties = "spring.datasource.url=jdbc:h2:file:${java.io.tmpdir}/arsenal-backup-it-${random.uuid}/db;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE")
class BackupIntegrationTest extends IntegrationTestBase {

    @Test
    void backupContainsDatabaseAndKey() throws Exception {
        Client admin = admin();
        admin.post("/api/weapons", java.util.Map.of("category", "PISTOL", "make", "BackupMe")).ok();
        var r = admin.get("/api/admin/backup").ok();
        assertThat(r.disposition).contains("arsenal-backup-");
        assertThat(CommunityAndGdprIntegrationTest.zipEntries(r.bytes)).contains("db/database-backup.zip", "secret.key", "RESTORE.txt");
        // the inner database backup is a real zip with the H2 file
        try (var outer = new ZipInputStream(new ByteArrayInputStream(r.bytes))) {
            for (var e = outer.getNextEntry(); e != null; e = outer.getNextEntry()) {
                if (e.getName().equals("db/database-backup.zip")) {
                    assertThat(CommunityAndGdprIntegrationTest.zipEntries(outer.readAllBytes())).anyMatch(n -> n.endsWith(".mv.db"));
                }
            }
        }
    }
}
