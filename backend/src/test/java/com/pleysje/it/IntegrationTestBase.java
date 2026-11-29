package com.pleysje.it;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.net.CookieManager;
import java.net.HttpCookie;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Starts the complete application on a random port with an in-memory database and talks to it over HTTP,
 * exactly like the browser does (session cookie + CSRF token). Tests create their own users with unique
 * e-mail addresses so they do not depend on each other.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "arsenal.data-dir=${java.io.tmpdir}/arsenal-it-${random.uuid}",
        "arsenal.setup-key=" + IntegrationTestBase.SETUP_KEY,
        "spring.datasource.url=jdbc:h2:mem:it;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH;DB_CLOSE_DELAY=-1"})
public abstract class IntegrationTestBase {

    public static final String SETUP_KEY = "TEST-SETUP-KEY-0001";
    public static final String ADMIN_EMAIL = "admin@it.example";
    public static final String PASSWORD = "Integration123";
    private static final AtomicInteger COUNTER = new AtomicInteger();

    @LocalServerPort
    protected int port;

    @Autowired
    protected JsonMapper json;

    /** A browser-like client with its own cookie jar (= its own session). */
    public class Client {
        final CookieManager cookies = new CookieManager();
        final HttpClient http = HttpClient.newBuilder().cookieHandler(cookies).build();
        public Long id;
        public String email;

        String xsrf() throws Exception {
            if (cookies.getCookieStore().getCookies().stream().noneMatch(c -> c.getName().equals("XSRF-TOKEN"))) {
                http.send(HttpRequest.newBuilder(uri("/api/auth/csrf")).build(), HttpResponse.BodyHandlers.discarding());
            }
            return cookies.getCookieStore().getCookies().stream().filter(c -> c.getName().equals("XSRF-TOKEN"))
                    .map(HttpCookie::getValue).findFirst().orElse("");
        }

        public HttpResponse<byte[]> raw(String method, String path, HttpRequest.BodyPublisher body, String contentType)
                throws Exception {
            var b = HttpRequest.newBuilder(uri(path)).header("X-XSRF-TOKEN", xsrf()).method(method, body);
            if (contentType != null) {
                b.header("Content-Type", contentType);
            }
            return http.send(b.build(), HttpResponse.BodyHandlers.ofByteArray());
        }

        public Res send(String method, String path, Object body) throws Exception {
            String text = body == null ? null : body instanceof String s ? s : json.writeValueAsString(body);
            var r = raw(method, path, text == null ? HttpRequest.BodyPublishers.noBody()
                    : HttpRequest.BodyPublishers.ofString(text), "application/json");
            return new Res(r.statusCode(), r.body(), r.headers().firstValue("Content-Type").orElse(""),
                    r.headers().firstValue("Content-Disposition").orElse(""), r);
        }

        public Res get(String path) throws Exception {
            return send("GET", path, null);
        }

        public Res post(String path, Object body) throws Exception {
            return send("POST", path, body == null ? "{}" : body);
        }

        public Res put(String path, Object body) throws Exception {
            return send("PUT", path, body);
        }

        public Res delete(String path) throws Exception {
            return send("DELETE", path, null);
        }

        /** multipart/form-data upload of one file plus optional text fields (name, value, name, value...). */
        public Res upload(String path, String fileName, byte[] content, String... fields) throws Exception {
            String boundary = "----arsenal" + UUID.randomUUID();
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            for (int i = 0; i + 1 < fields.length; i += 2) {
                out.write(("--" + boundary + "\r\nContent-Disposition: form-data; name=\"" + fields[i] + "\"\r\n\r\n"
                        + fields[i + 1] + "\r\n").getBytes(StandardCharsets.UTF_8));
            }
            out.write(("--" + boundary + "\r\nContent-Disposition: form-data; name=\"file\"; filename=\"" + fileName
                    + "\"\r\nContent-Type: application/octet-stream\r\n\r\n").getBytes(StandardCharsets.UTF_8));
            out.write(content);
            out.write(("\r\n--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8));
            var r = raw("POST", path, HttpRequest.BodyPublishers.ofByteArray(out.toByteArray()),
                    "multipart/form-data; boundary=" + boundary);
            return new Res(r.statusCode(), r.body(), r.headers().firstValue("Content-Type").orElse(""), "", r);
        }
    }

    public class Res {
        public final int status;
        public final byte[] bytes;
        public final String contentType;
        public final String disposition;
        public final HttpResponse<byte[]> response;

        Res(int status, byte[] bytes, String contentType, String disposition, HttpResponse<byte[]> response) {
            this.status = status;
            this.bytes = bytes;
            this.contentType = contentType;
            this.disposition = disposition;
            this.response = response;
        }

        public JsonNode json() {
            return json.readTree(bytes);
        }

        public String text() {
            return new String(bytes, StandardCharsets.UTF_8);
        }

        public Res ok() {
            assertThat(status).as("HTTP status of %s", text()).isBetween(200, 299);
            return this;
        }

        public Res status(int expected) {
            assertThat(status).as("HTTP status of %s", text()).isEqualTo(expected);
            return this;
        }

        public String error() {
            return json().path("error").asString("");
        }
    }

    protected URI uri(String path) {
        return URI.create("http://localhost:" + port + path);
    }

    /** The administrator; the first-run setup is done on first use. */
    protected Client admin() throws Exception {
        Client c = new Client();
        if (c.get("/api/setup/status").json().path("setupRequired").asBoolean()) {
            c.post("/api/setup", java.util.Map.of("setupKey", SETUP_KEY, "email", ADMIN_EMAIL, "password", PASSWORD,
                    "firstName", "Ad", "lastName", "Min", "rangeMode", false)).ok();
        }
        JsonNode me = c.post("/api/auth/login", java.util.Map.of("email", ADMIN_EMAIL, "password", PASSWORD)).ok().json();
        c.id = me.get("id").asLong();
        c.email = ADMIN_EMAIL;
        return c;
    }

    /** A new, registered and logged in user. */
    protected Client user(String firstName) throws Exception {
        admin(); // make sure setup is done
        Client c = new Client();
        String email = firstName.toLowerCase() + "." + COUNTER.incrementAndGet() + "." + UUID.randomUUID().toString().substring(0, 6)
                + "@it.example";
        JsonNode me = c.post("/api/auth/register", java.util.Map.of("email", email, "password", PASSWORD, "firstName", firstName,
                "lastName", "Tester", "acceptPrivacy", true, "acceptRangeSharing", true)).ok().json();
        c.id = me.get("id").asLong();
        c.email = email;
        return c;
    }

    /** Fills in the profile so forms can be generated. */
    protected void completeProfile(Client c) throws Exception {
        c.put("/api/me", java.util.Map.ofEntries(java.util.Map.entry("email", c.email), java.util.Map.entry("firstName", "Ton"),
                java.util.Map.entry("lastName", "Kuypers"), java.util.Map.entry("birthDate", "1985-04-12"),
                java.util.Map.entry("birthPlace", "Gent"), java.util.Map.entry("nationalNumber", "85041212369"),
                java.util.Map.entry("nationality", "Belg"), java.util.Map.entry("mobile", "0470123456"),
                java.util.Map.entry("street", "Kerkstraat"), java.util.Map.entry("houseNumber", "12"),
                java.util.Map.entry("postalCode", "9000"), java.util.Map.entry("city", "Gent"),
                java.util.Map.entry("language", "nl"), java.util.Map.entry("reminderEmails", true),
                java.util.Map.entry("rangeEmails", true))).ok();
    }

    protected void settings(Client admin, boolean rangeMode, boolean registrationOpen, boolean noticeboard) throws Exception {
        admin.put("/api/admin/settings", java.util.Map.of("rangeMode", rangeMode, "registrationOpen", registrationOpen,
                "noticeboardEnabled", noticeboard, "rangeName", "IT Range", "dataRetentionMonths", 60)).ok();
    }
}
