package com.pleysje.service;

import com.pleysje.web.ApiException;
import java.util.Base64;

/** Content checks for uploaded files: the type is detected from the bytes, never trusted from the browser. */
public final class Uploads {

    public static final long MAX_FILE = 15L * 1024 * 1024;
    public static final int MAX_SIGNATURE = 600 * 1024;

    private Uploads() {
    }

    /** Returns the detected content type, or null when the type is not allowed. */
    public static String sniff(byte[] b) {
        if (b == null || b.length < 12) {
            return null;
        }
        if ((b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xD8 && (b[2] & 0xFF) == 0xFF) {
            return "image/jpeg";
        }
        if ((b[0] & 0xFF) == 0x89 && b[1] == 'P' && b[2] == 'N' && b[3] == 'G') {
            return "image/png";
        }
        if (b[0] == 'R' && b[1] == 'I' && b[2] == 'F' && b[3] == 'F' && b[8] == 'W' && b[9] == 'E' && b[10] == 'B' && b[11] == 'P') {
            return "image/webp";
        }
        if (b[0] == 'G' && b[1] == 'I' && b[2] == 'F') {
            return "image/gif";
        }
        if (b[0] == '%' && b[1] == 'P' && b[2] == 'D' && b[3] == 'F') {
            return "application/pdf";
        }
        return null;
    }

    public static boolean isImage(String contentType) {
        return contentType != null && contentType.startsWith("image/");
    }

    /** Decodes a "data:image/png;base64,..." signature drawn in the browser. */
    public static byte[] signaturePng(String dataUrl) {
        if (dataUrl == null || !dataUrl.startsWith("data:image/png;base64,")) {
            throw ApiException.bad("signature_invalid", "Signature must be a PNG data URL");
        }
        byte[] png = Base64.getDecoder().decode(dataUrl.substring("data:image/png;base64,".length()));
        if (png.length > MAX_SIGNATURE || !"image/png".equals(sniff(png))) {
            throw ApiException.bad("signature_invalid", "Signature must be a PNG under 600 kB");
        }
        return png;
    }

    public static String safeFileName(String name) {
        if (name == null || name.isBlank()) {
            return "file";
        }
        String n = name.replaceAll("[\\\\/:*?\"<>|\\r\\n]", "_").trim();
        return n.length() > 150 ? n.substring(n.length() - 150) : n;
    }
}
