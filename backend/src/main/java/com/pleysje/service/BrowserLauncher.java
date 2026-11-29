package com.pleysje.service;

import java.util.List;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * Desktop mode (the Windows / macOS / Linux executables): opens the browser on start-up.
 * There is no visible console there, so on first run the setup key is passed in the URL
 * fragment (never sent to the server). Only enabled with arsenal.desktop=true, which also
 * binds the server to 127.0.0.1 (see application-desktop.yml).
 */
@Component
public class BrowserLauncher {

    private static final Logger log = LoggerFactory.getLogger(BrowserLauncher.class);

    private final SetupService setup;
    private final boolean desktop;
    private final int port;

    public BrowserLauncher(SetupService setup, @Value("${arsenal.desktop:false}") boolean desktop,
                           @Value("${server.port:8080}") int port) {
        this.setup = setup;
        this.desktop = desktop;
        this.port = port;
    }

    @EventListener(ApplicationReadyEvent.class)
    @Order(100) // after SetupService generated the key
    public void open() {
        if (!desktop) {
            return;
        }
        String url = "http://localhost:" + port + "/";
        String key = setup.currentKey();
        if (key != null) {
            url += "setup#key=" + key;
        }
        String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        List<String> cmd = os.contains("win") ? List.of("rundll32", "url.dll,FileProtocolHandler", url)
                : os.contains("mac") ? List.of("open", url)
                : List.of("xdg-open", url);
        try {
            new ProcessBuilder(cmd).inheritIO().start();
        } catch (Exception e) {
            log.info("Open {} in your browser", url.replaceAll("#key=.*", ""));
        }
    }
}
