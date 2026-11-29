package com.pleysje.config;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "arsenal")
public record ArsenalProperties(
        String dataDir,
        String encryptionKey,
        String publicUrl,
        String mailFrom,
        List<Integer> reminderDays,
        boolean secureCookies,
        String setupKey) {

    public ArsenalProperties {
        if (reminderDays == null || reminderDays.isEmpty()) {
            reminderDays = List.of(90, 30, 7);
        }
    }
}
