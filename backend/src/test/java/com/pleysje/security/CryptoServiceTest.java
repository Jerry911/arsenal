package com.pleysje.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.pleysje.config.ArsenalProperties;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CryptoServiceTest {

    @TempDir
    Path dir;

    private ArsenalProperties props(String key) {
        return new ArsenalProperties(dir.toString(), key, "http://localhost", "a@b", List.of(), false, null);
    }

    @Test
    void stringRoundTripUsesRandomIv() {
        CryptoService c = new CryptoService(props(null));
        String a = c.encrypt("85.04.12-123.69");
        String b = c.encrypt("85.04.12-123.69");
        assertThat(a).startsWith("v1:").isNotEqualTo(b).doesNotContain("85.04");
        assertThat(c.decrypt(a)).isEqualTo("85.04.12-123.69");
        assertThat(c.decrypt(b)).isEqualTo("85.04.12-123.69");
    }

    @Test
    void bytesRoundTrip() {
        CryptoService c = new CryptoService(props(null));
        byte[] data = {1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13};
        byte[] enc = c.encryptBytes(data);
        assertThat(enc).hasSize(data.length + 12 + 16).isNotEqualTo(data);
        assertThat(c.decryptBytes(enc)).isEqualTo(data);
    }

    @Test
    void nullAndEmptyAndLegacyValuesPassThrough() {
        CryptoService c = new CryptoService(props(null));
        assertThat(c.encrypt(null)).isNull();
        assertThat(c.encrypt("")).isEmpty();
        assertThat(c.decrypt("plain old value")).isEqualTo("plain old value");
        assertThat(c.encryptBytes(null)).isNull();
    }

    @Test
    void generatedKeyIsStoredAndReused() throws Exception {
        String enc = new CryptoService(props(null)).encrypt("secret");
        assertThat(Files.readString(dir.resolve("secret.key")).trim()).hasSize(44);
        assertThat(new CryptoService(props(null)).decrypt(enc)).isEqualTo("secret");
    }

    @Test
    void wrongKeyCannotDecrypt() {
        String enc = new CryptoService(props(null)).encrypt("secret");
        String otherKey = Base64.getEncoder().encodeToString(new byte[32]);
        CryptoService other = new CryptoService(props(otherKey));
        assertThatThrownBy(() -> other.decrypt(enc)).isInstanceOf(IllegalStateException.class).hasMessageContaining("key");
    }

    @Test
    void keyMustBe32Bytes() {
        assertThatThrownBy(() -> new CryptoService(props(Base64.getEncoder().encodeToString(new byte[16]))))
                .isInstanceOf(IllegalStateException.class);
    }
}
