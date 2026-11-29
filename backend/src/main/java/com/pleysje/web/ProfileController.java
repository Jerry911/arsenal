package com.pleysje.web;

import com.pleysje.security.CurrentUser;
import com.pleysje.service.GdprService;
import com.pleysje.service.FormService;
import com.pleysje.service.UserService;
import com.pleysje.web.Dtos.PasswordChange;
import com.pleysje.web.Dtos.PasswordConfirm;
import com.pleysje.web.Dtos.Profile;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** The logged in user's own data. There is no way to read or change another user's profile here. */
@RestController
@RequestMapping("/api/me")
public class ProfileController {

    private final CurrentUser current;
    private final UserService users;
    private final GdprService gdpr;
    private final com.pleysje.service.TransferService transfer;

    public ProfileController(CurrentUser current, UserService users, GdprService gdpr,
                             com.pleysje.service.TransferService transfer) {
        this.transfer = transfer;
        this.current = current;
        this.users = users;
        this.gdpr = gdpr;
    }

    @GetMapping
    public Map<String, Object> get() {
        var u = current.user();
        return Map.of("profile", Profile.of(u), "missingForModel4", FormService.missingProfileFields(u));
    }

    @PutMapping
    public Profile update(@Valid @RequestBody Profile p) {
        return Profile.of(users.updateProfile(current.id(), p));
    }

    @PostMapping("/password")
    public Map<String, Boolean> password(@Valid @RequestBody PasswordChange req) {
        users.changePassword(current.id(), req.currentPassword(), req.newPassword());
        return Map.of("ok", true);
    }

    @PostMapping("/range-consent")
    public Profile rangeConsent(@RequestBody Map<String, Boolean> body) {
        return Profile.of(users.setRangeSharing(current.id(), Boolean.TRUE.equals(body.get("accepted"))));
    }

    @PostMapping("/privacy-consent")
    public Profile privacyConsent() {
        return Profile.of(users.acceptPrivacy(current.id()));
    }

    /** GDPR: download all personal data as JSON. */
    @GetMapping("/export")
    public ResponseEntity<Map<String, Object>> export() {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"arsenal-export-" + LocalDate.now() + ".json\"")
                .contentType(MediaType.APPLICATION_JSON)
                .body(gdpr.export(current.id()));
    }

    /** Everything, including photos and documents, as a ZIP that can be imported in another installation. */
    @GetMapping("/export.zip")
    public ResponseEntity<byte[]> exportZip() throws java.io.IOException {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"arsenal-" + LocalDate.now() + ".zip\"")
                .contentType(MediaType.parseMediaType("application/zip"))
                .body(transfer.exportZip(current.id()));
    }

    /** Imports an export ZIP from another Arsenal installation (adds to the existing data). */
    @PostMapping(value = "/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public com.pleysje.service.TransferService.ImportResult importZip(
            @org.springframework.web.bind.annotation.RequestParam("file") org.springframework.web.multipart.MultipartFile file)
            throws java.io.IOException {
        return transfer.importZip(current.id(), file.getBytes());
    }

    /** GDPR: delete the account and all data. Requires the password. */
    @DeleteMapping
    public Map<String, Boolean> delete(@Valid @RequestBody PasswordConfirm req, HttpServletRequest request) {
        users.deleteAccount(current.id(), req.password(), true);
        SecurityContextHolder.clearContext();
        HttpSession s = request.getSession(false);
        if (s != null) {
            s.invalidate();
        }
        return Map.of("deleted", true);
    }

    @GetMapping("/model4-missing")
    public List<String> missing() {
        return FormService.missingProfileFields(current.user());
    }
}
