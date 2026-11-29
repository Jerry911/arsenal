package com.pleysje.web;

import com.pleysje.service.SetupService;
import com.pleysje.service.SetupService.SetupRequest;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/setup")
public class SetupController {

    private final SetupService setup;

    public SetupController(SetupService setup) {
        this.setup = setup;
    }

    @GetMapping("/status")
    public Map<String, Boolean> status() {
        return Map.of("setupRequired", setup.setupRequired());
    }

    @PostMapping
    public Map<String, Object> complete(@RequestBody SetupRequest req) {
        var u = setup.completeSetup(req);
        return Map.of("ok", true, "email", u.email);
    }
}
