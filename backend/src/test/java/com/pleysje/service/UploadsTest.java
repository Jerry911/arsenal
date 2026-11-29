package com.pleysje.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.pleysje.web.ApiException;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import org.junit.jupiter.api.Test;

class UploadsTest {

    static byte[] pad(byte[] head) {
        byte[] b = new byte[64];
        System.arraycopy(head, 0, b, 0, head.length);
        return b;
    }

    @Test
    void detectsAllowedTypesFromContent() {
        assertThat(Uploads.sniff(pad(new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF}))).isEqualTo("image/jpeg");
        assertThat(Uploads.sniff(pad(new byte[]{(byte) 0x89, 'P', 'N', 'G'}))).isEqualTo("image/png");
        assertThat(Uploads.sniff(pad("RIFF0000WEBP".getBytes(StandardCharsets.US_ASCII)))).isEqualTo("image/webp");
        assertThat(Uploads.sniff(pad("GIF89a".getBytes(StandardCharsets.US_ASCII)))).isEqualTo("image/gif");
        assertThat(Uploads.sniff(pad("%PDF-1.7".getBytes(StandardCharsets.US_ASCII)))).isEqualTo("application/pdf");
    }

    @Test
    void rejectsEverythingElse() {
        assertThat(Uploads.sniff(pad("<html><script>".getBytes(StandardCharsets.US_ASCII)))).isNull();
        assertThat(Uploads.sniff(pad("MZ".getBytes(StandardCharsets.US_ASCII)))).isNull();
        assertThat(Uploads.sniff(new byte[3])).isNull();
        assertThat(Uploads.sniff(null)).isNull();
    }

    @Test
    void signatureMustBeAPngDataUrl() throws Exception {
        byte[] png = com.pleysje.pdf.TestForms.png();
        String ok = "data:image/png;base64," + Base64.getEncoder().encodeToString(png);
        assertThat(Uploads.signaturePng(ok)).isEqualTo(png);
        assertThatThrownBy(() -> Uploads.signaturePng("data:image/jpeg;base64,AAAA")).isInstanceOf(ApiException.class);
        assertThatThrownBy(() -> Uploads.signaturePng("data:image/png;base64," + Base64.getEncoder().encodeToString(new byte[40])))
                .isInstanceOf(ApiException.class);
        assertThatThrownBy(() -> Uploads.signaturePng(null)).isInstanceOf(ApiException.class);
    }

    @Test
    void fileNamesAreSanitised() {
        assertThat(Uploads.safeFileName("../../etc/passwd")).doesNotContain("/");
        assertThat(Uploads.safeFileName("a\\b:c*d?.pdf")).isEqualTo("a_b_c_d_.pdf");
        assertThat(Uploads.safeFileName(null)).isEqualTo("file");
        assertThat(Uploads.safeFileName("x".repeat(300))).hasSize(150);
    }
}
