package com.pleysje;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.CookieManager;
import java.net.HttpCookie;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

/** End-to-end: two users can never see each other's weapons. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {"arsenal.data-dir=${java.io.tmpdir}/arsenal-test-${random.uuid}",
                "spring.datasource.url=jdbc:h2:mem:test;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH"})
class ApiSecurityTest {

    @LocalServerPort
    int port;

    class Client {
        final CookieManager cookies = new CookieManager();
        final HttpClient http = HttpClient.newBuilder().cookieHandler(cookies).build();

        HttpResponse<String> send(String method, String path, String json) throws Exception {
            if (cookies.getCookieStore().getCookies().stream().noneMatch(c -> c.getName().equals("XSRF-TOKEN"))) {
                http.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/auth/csrf")).build(),
                        HttpResponse.BodyHandlers.ofString());
            }
            String xsrf = cookies.getCookieStore().getCookies().stream().filter(c -> c.getName().equals("XSRF-TOKEN"))
                    .map(HttpCookie::getValue).findFirst().orElse("");
            var b = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                    .header("Content-Type", "application/json").header("X-XSRF-TOKEN", xsrf)
                    .method(method, json == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(json));
            return http.send(b.build(), HttpResponse.BodyHandlers.ofString());
        }
    }

    @Test
    void usersAreIsolated() throws Exception {
        Client alice = new Client();
        Client bob = new Client();
        assertThat(alice.send("POST", "/api/auth/register", """
                {"email":"alice@example.be","password":"AlicePassword1","firstName":"Alice","lastName":"A","acceptPrivacy":true}""")
                .statusCode()).isEqualTo(200);
        assertThat(bob.send("POST", "/api/auth/register", """
                {"email":"bob@example.be","password":"BobPassword12","firstName":"Bob","lastName":"B","acceptPrivacy":true}""")
                .statusCode()).isEqualTo(200);

        var created = alice.send("POST", "/api/weapons", """
                {"category":"PISTOL","make":"Walther","model":"Q5","serialNumber":"SECRET1"}""");
        assertThat(created.statusCode()).isEqualTo(200);
        String id = created.body().replaceAll(".*\"id\":(\\d+).*", "$1");

        assertThat(bob.send("GET", "/api/weapons", null).body()).isEqualTo("[]");
        assertThat(bob.send("GET", "/api/weapons/" + id, null).statusCode()).isEqualTo(404);
        assertThat(bob.send("DELETE", "/api/weapons/" + id, null).statusCode()).isEqualTo(404);
        assertThat(bob.send("GET", "/api/admin/users", null).statusCode()).isEqualTo(403);
        assertThat(alice.send("GET", "/api/weapons", null).body()).contains("SECRET1");

        // photos and messages are private too
        String aliceId = alice.send("GET", "/api/auth/me", null).body().replaceAll(".*\"id\":(\\d+).*", "$1");
        assertThat(bob.send("POST", "/api/messages", "{\"recipientId\":" + aliceId + ",\"body\":\"hi\"}").statusCode()).isEqualTo(403);
        assertThat(bob.send("GET", "/api/weapons/" + id + "/attachments", null).statusCode()).isEqualTo(404);
        assertThat(bob.send("GET", "/api/household", null).body()).isEqualTo("[]");

        // anonymous
        assertThat(new Client().send("GET", "/api/weapons", null).statusCode()).isEqualTo(401);

        // GDPR delete
        assertThat(alice.send("DELETE", "/api/me", "{\"password\":\"AlicePassword1\"}").statusCode()).isEqualTo(200);
        assertThat(alice.send("GET", "/api/weapons", null).statusCode()).isEqualTo(401);
    }

    @Test
    void writesWithoutCsrfTokenAreRejected() throws Exception {
        var http = HttpClient.newHttpClient();
        var r = http.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/auth/login"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString("{\"email\":\"x@y.be\",\"password\":\"x\"}")).build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(r.statusCode()).isEqualTo(403);
    }

    @Test
    void writeSampleTemplateForManualTesting() throws Exception {
        Files.write(Path.of(System.getProperty("java.io.tmpdir"), "arsenal-test-form.pdf"),
                com.pleysje.pdf.TestForms.fillableForm());
    }
}
