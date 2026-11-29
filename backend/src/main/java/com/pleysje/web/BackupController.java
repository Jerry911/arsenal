package com.pleysje.web;

import com.pleysje.config.ArsenalProperties;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import javax.sql.DataSource;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Full backup of the installation (administrators): the H2 database plus the encryption key, as one ZIP.
 * For PostgreSQL, use pg_dump and back up the key yourself.
 */
@RestController
public class BackupController {

    private final DataSource dataSource;
    private final Environment env;
    private final ArsenalProperties props;

    public BackupController(DataSource dataSource, Environment env, ArsenalProperties props) {
        this.dataSource = dataSource;
        this.env = env;
        this.props = props;
    }

    @GetMapping("/api/admin/backup")
    public ResponseEntity<byte[]> backup() throws IOException {
        String url = env.getProperty("spring.datasource.url", "");
        if (!url.startsWith("jdbc:h2:")) {
            throw new ApiException(HttpStatus.CONFLICT, "backup_external_db",
                    "The database is external (PostgreSQL): back it up with pg_dump, and keep a copy of the encryption key.");
        }
        if (url.startsWith("jdbc:h2:mem:")) {
            throw new ApiException(HttpStatus.CONFLICT, "backup_memory_db", "An in-memory database cannot be backed up.");
        }
        Path tmp = Files.createTempFile("arsenal-db-", ".zip");
        Files.delete(tmp);
        try {
            new JdbcTemplate(dataSource).execute("BACKUP TO '" + tmp.toAbsolutePath().toString().replace("'", "''") + "'");
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            try (ZipOutputStream zip = new ZipOutputStream(out)) {
                zip.putNextEntry(new ZipEntry("db/database-backup.zip"));
                zip.write(Files.readAllBytes(tmp));
                zip.closeEntry();
                Path key = Path.of(props.dataDir(), "secret.key");
                if (Files.exists(key)) {
                    zip.putNextEntry(new ZipEntry("secret.key"));
                    zip.write(Files.readAllBytes(key));
                    zip.closeEntry();
                }
                zip.putNextEntry(new ZipEntry("RESTORE.txt"));
                zip.write(("""
                        Arsenal backup

                        Contains the database and the encryption key (secret.key), unless the key is set with
                        ARSENAL_ENCRYPTION_KEY - then keep that value yourself.
                        KEEP THIS FILE SAFE: with it, all data can be read.

                        To restore:
                        1. Stop Arsenal.
                        2. In the data directory (Docker: /data, desktop: ~/.arsenal) remove the folder db/.
                        3. Unzip db/database-backup.zip into <data dir>/db/ (it contains arsenal.mv.db).
                        4. Put secret.key in the data directory.
                        5. Start Arsenal.
                        """).getBytes(StandardCharsets.UTF_8));
                zip.closeEntry();
            }
            String name = "arsenal-backup-" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmm")) + ".zip";
            return ResponseEntity.ok()
                    .contentType(MediaType.parseMediaType("application/zip"))
                    .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + name + "\"")
                    .header(HttpHeaders.CACHE_CONTROL, "no-store")
                    .body(out.toByteArray());
        } finally {
            Files.deleteIfExists(tmp); // never leave a copy of the database behind
        }
    }
}
