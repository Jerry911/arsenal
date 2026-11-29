package com.pleysje.web;

import com.pleysje.domain.AppSettings;
import com.pleysje.domain.Enums.FormType;
import com.pleysje.domain.Enums.Role;
import com.pleysje.domain.Province;
import com.pleysje.domain.ProvinceTemplate;
import com.pleysje.domain.User;
import com.pleysje.pdf.EfpPayload;
import com.pleysje.pdf.FormData;
import com.pleysje.pdf.Model4Data;
import com.pleysje.pdf.Model9Payload;
import com.pleysje.pdf.Model4Payload;
import com.pleysje.pdf.TemplateFiller;
import com.pleysje.repo.ProvinceTemplateRepository;
import com.pleysje.repo.UserRepository;
import com.pleysje.security.CurrentUser;
import com.pleysje.service.SettingsService;
import com.pleysje.service.UserService;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import java.io.IOException;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/**
 * Administration. Administrators manage accounts (name, e-mail, role, status) but cannot read
 * other users' weapons, licences or identity details.
 */
@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private final UserRepository users;
    private final UserService userService;
    private final SettingsService settings;
    private final ProvinceTemplateRepository templates;
    private final CurrentUser current;
    private final JsonMapper json;

    public AdminController(UserRepository users, UserService userService, SettingsService settings,
                           ProvinceTemplateRepository templates, CurrentUser current, JsonMapper json) {
        this.users = users;
        this.userService = userService;
        this.settings = settings;
        this.templates = templates;
        this.current = current;
        this.json = json;
    }

    // ---------------- users ----------------

    public record AdminUser(Long id, String email, String firstName, String lastName, String role, boolean enabled,
                            Instant createdAt, Instant lastLoginAt) {
        static AdminUser of(User u) {
            return new AdminUser(u.id, u.email, u.firstName, u.lastName, u.role.name(), u.enabled, u.createdAt, u.lastLoginAt);
        }
    }

    public record NewUser(@NotBlank @Email String email, @NotBlank String firstName, @NotBlank String lastName,
                          Role role, String language) {
    }

    @GetMapping("/users")
    public List<AdminUser> users() {
        return users.findAllByOrderByLastNameAscFirstNameAsc().stream().map(AdminUser::of).toList();
    }

    @PostMapping("/users")
    public Map<String, Object> createUser(@RequestBody NewUser req) {
        String temp = UserService.generatePassword();
        boolean rangeMode = settings.get().rangeMode;
        // The member must accept the privacy statement (and range sharing) at first login.
        User u = userService.create(req.email(), temp, req.firstName(), req.lastName(), req.language(),
                req.role() == null ? Role.USER : req.role(), false, false);
        return Map.of("user", AdminUser.of(u), "temporaryPassword", temp, "rangeMode", rangeMode);
    }

    public record UserPatch(Role role, Boolean enabled) {
    }

    @PatchMapping("/users/{id}")
    @Transactional
    public AdminUser patch(@PathVariable Long id, @RequestBody UserPatch patch) {
        User u = users.findById(id).orElseThrow(ApiException::notFound);
        boolean losesAdmin = u.role == Role.ADMIN && ((patch.role() != null && patch.role() != Role.ADMIN)
                || Boolean.FALSE.equals(patch.enabled()));
        if (losesAdmin && users.countByRole(Role.ADMIN) <= 1) {
            throw new ApiException(HttpStatus.CONFLICT, "last_admin", "There must be at least one administrator");
        }
        if (patch.role() != null) {
            u.role = patch.role();
        }
        if (patch.enabled() != null) {
            if (!patch.enabled() && u.id.equals(current.id())) {
                throw ApiException.bad("self_disable", "You cannot disable your own account");
            }
            u.enabled = patch.enabled();
        }
        return AdminUser.of(users.save(u));
    }

    @PostMapping("/users/{id}/reset-password")
    public Map<String, String> resetPassword(@PathVariable Long id) {
        return Map.of("temporaryPassword", userService.resetPassword(id));
    }

    @DeleteMapping("/users/{id}")
    public ResponseEntity<Void> deleteUser(@PathVariable Long id) {
        if (id.equals(current.id())) {
            throw ApiException.bad("self_delete", "Delete your own account from your profile");
        }
        userService.deleteAccount(id, null, false);
        return ResponseEntity.noContent().build();
    }

    // ---------------- settings ----------------

    @GetMapping("/settings")
    public AppSettings getSettings() {
        return settings.get();
    }

    @PutMapping("/settings")
    public AppSettings putSettings(@RequestBody AppSettings in) {
        AppSettings s = settings.get();
        s.rangeMode = in.rangeMode;
        s.registrationOpen = in.registrationOpen;
        s.rangeName = blank(in.rangeName);
        s.rangeAddress = blank(in.rangeAddress);
        s.rangeEmail = blank(in.rangeEmail);
        s.rangePhone = blank(in.rangePhone);
        s.privacyContact = blank(in.privacyContact);
        s.dataRetentionMonths = Math.max(0, Math.min(240, in.dataRetentionMonths));
        s.noticeboardEnabled = in.noticeboardEnabled;
        return settings.save(s);
    }

    // ---------------- province templates ----------------

    public record TemplateSummary(String province, String nameNl, String nameFr, String fileName, Instant uploadedAt,
                                  int fieldCount, int mappedCount, String authorityAddress) {
    }

    @GetMapping("/templates")
    @Transactional(readOnly = true)
    public List<TemplateSummary> templates(@RequestParam(defaultValue = "MODEL4") FormType form) {
        return Arrays.stream(Province.values()).map(p -> {
            ProvinceTemplate t = templates.findByProvinceAndFormType(p, form).orElse(null);
            int fields = 0;
            int mapped = 0;
            if (t != null && t.pdf != null) {
                try {
                    fields = TemplateFiller.fields(t.pdf).size();
                } catch (IOException ignored) {
                    // broken pdf, shown as 0 fields
                }
                mapped = (int) mapping(t).values().stream().filter(v -> v != null && !v.isBlank()).count();
            }
            return new TemplateSummary(p.name(), p.nameNl(), p.nameFr(), t == null ? null : t.fileName,
                    t == null ? null : t.uploadedAt, fields, mapped, t == null ? null : t.authorityAddress);
        }).toList();
    }

    @GetMapping("/templates/{province}")
    @Transactional(readOnly = true)
    public Map<String, Object> template(@PathVariable Province province, @RequestParam(defaultValue = "MODEL4") FormType form)
            throws IOException {
        ProvinceTemplate t = templates.findByProvinceAndFormType(province, form).orElse(null);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("province", province.name());
        out.put("formType", form.name());
        out.put("fileName", t == null ? null : t.fileName);
        out.put("authorityAddress", t == null ? null : t.authorityAddress);
        out.put("fields", t == null || t.pdf == null ? List.of() : TemplateFiller.fields(t.pdf));
        out.put("mapping", t == null ? Map.of() : mapping(t));
        out.put("keys", switch (form) {
            case MODEL9 -> FormData.model9Catalogue();
            case EFP -> FormData.efpCatalogue();
            default -> Model4Data.catalogue();
        });
        return out;
    }

    @PostMapping(value = "/templates/{province}/pdf", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Transactional
    public Map<String, Object> upload(@PathVariable Province province, @RequestParam(defaultValue = "MODEL4") FormType form,
                                      @RequestParam("file") MultipartFile file) throws IOException {
        byte[] bytes = file.getBytes();
        List<TemplateFiller.FieldInfo> fields;
        try {
            fields = TemplateFiller.fields(bytes);
        } catch (IOException e) {
            throw ApiException.bad("pdf_invalid", "This file is not a readable PDF");
        }
        if (fields.isEmpty()) {
            throw ApiException.bad("pdf_no_fields",
                    "This PDF has no fillable form fields. Use the built-in layout for this province.");
        }
        ProvinceTemplate t = templates.findByProvinceAndFormType(province, form).orElseGet(ProvinceTemplate::new);
        t.province = province;
        t.formType = form;
        t.pdf = bytes;
        t.fileName = file.getOriginalFilename();
        Map<String, String> mapping = new LinkedHashMap<>();
        for (var f : fields) {
            mapping.put(f.name(), f.suggestion() == null ? "" : f.suggestion());
        }
        t.mappingJson = json.writeValueAsString(mapping);
        templates.save(t);
        return template(province, form);
    }

    public record TemplateUpdate(Map<String, String> mapping, String authorityAddress) {
    }

    @PutMapping("/templates/{province}")
    @Transactional
    public Map<String, Object> saveTemplate(@PathVariable Province province, @RequestParam(defaultValue = "MODEL4") FormType form,
                                            @RequestBody TemplateUpdate req) throws IOException {
        ProvinceTemplate t = templates.findByProvinceAndFormType(province, form).orElseGet(ProvinceTemplate::new);
        t.province = province;
        t.formType = form;
        if (req.mapping() != null) {
            t.mappingJson = json.writeValueAsString(req.mapping());
        }
        t.authorityAddress = blank(req.authorityAddress());
        templates.save(t);
        return template(province, form);
    }

    @DeleteMapping("/templates/{province}/pdf")
    @Transactional
    public Map<String, Object> deletePdf(@PathVariable Province province, @RequestParam(defaultValue = "MODEL4") FormType form)
            throws IOException {
        templates.findByProvinceAndFormType(province, form).ifPresent(t -> {
            t.pdf = null;
            t.fileName = null;
            t.mappingJson = "{}";
            templates.save(t);
        });
        return template(province, form);
    }

    @GetMapping("/templates/{province}/mapping.json")
    @Transactional(readOnly = true)
    public ResponseEntity<Map<String, Object>> exportMapping(@PathVariable Province province,
                                                             @RequestParam(defaultValue = "MODEL4") FormType form) {
        ProvinceTemplate t = templates.findByProvinceAndFormType(province, form).orElseThrow(ApiException::notFound);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("format", "arsenal-mapping-v1");
        out.put("province", province.name());
        out.put("formType", form.name());
        out.put("pdfFileName", t.fileName);
        out.put("authorityAddress", t.authorityAddress);
        out.put("mapping", mapping(t));
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + province.name().toLowerCase() + "." + form.name().toLowerCase() + ".mapping.json\"")
                .body(out);
    }

    /** Fills the template with fictitious sample data so the mapping can be checked. */
    @GetMapping("/templates/{province}/test")
    @Transactional(readOnly = true)
    public ResponseEntity<byte[]> test(@PathVariable Province province, @RequestParam(defaultValue = "MODEL4") FormType form)
            throws IOException {
        ProvinceTemplate t = templates.findByProvinceAndFormType(province, form).orElseThrow(ApiException::notFound);
        if (t.pdf == null) {
            throw ApiException.notFound();
        }
        String lang = province.formLanguage("nl");
        Map<String, String> data = switch (form) {
            case MODEL9 -> FormData.model9(sampleUser(), sampleModel9(province), samplePayload(province).weapons().getFirst(), lang);
            case EFP -> FormData.efp(sampleUser(), sampleEfp(province), lang);
            default -> Model4Data.build(sampleUser(), samplePayload(province), lang);
        };
        byte[] pdf = TemplateFiller.fill(t.pdf, mapping(t), data, false);
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"test-" + province.name().toLowerCase() + ".pdf\"")
                .body(pdf);
    }

    @GetMapping("/templates/{province}/original")
    @Transactional(readOnly = true)
    public ResponseEntity<byte[]> original(@PathVariable Province province, @RequestParam(defaultValue = "MODEL4") FormType form) {
        ProvinceTemplate t = templates.findByProvinceAndFormType(province, form).orElseThrow(ApiException::notFound);
        if (t.pdf == null) {
            throw ApiException.notFound();
        }
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + t.fileName + "\"").body(t.pdf);
    }

    // ---------------- helpers ----------------

    private Map<String, String> mapping(ProvinceTemplate t) {
        return json.readValue(t.mappingJson == null ? "{}" : t.mappingJson, new TypeReference<LinkedHashMap<String, String>>() {
        });
    }

    private static String blank(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    static User sampleUser() {
        User u = new User();
        u.firstName = "Jan";
        u.lastName = "Peeters";
        u.birthDate = LocalDate.of(1985, 4, 12);
        u.birthPlace = "Gent";
        u.nationalNumber = "85.04.12-123.45";
        u.nationality = "Belg";
        u.profession = "Bediende";
        u.street = "Voorbeeldstraat";
        u.houseNumber = "12";
        u.box = "3";
        u.postalCode = "9000";
        u.city = "Gent";
        u.country = "België";
        u.phone = "09 123 45 67";
        u.mobile = "0470 12 34 56";
        u.email = "jan.peeters@example.org";
        return u;
    }

    static Model4Payload samplePayload(Province p) {
        var w = new Model4Payload.WeaponItem(null, com.pleysje.domain.Enums.WeaponCategory.PISTOL,
                com.pleysje.domain.Enums.ActionType.SEMI_AUTOMATIC, "Glock", "17 Gen5", "9x19mm", "ABC123", 17, 114, 202, false);
        return new Model4Payload(p, null, com.pleysje.domain.Enums.Model4Reason.SPORT_SHOOTING, "Sportschieten ISSF/IPSC",
                List.of(w), new Model4Payload.Seller("DEALER", "Wapenhandel Voorbeeld", "AH-12345", "Marktplein 1, 9000 Gent"),
                "SSL-123456", LocalDate.now().plusYears(2), "Schietclub Voorbeeld", null, "Gent", LocalDate.now(),
                List.of("ID_COPY", "MEDICAL_CERTIFICATE", "SPORT_LICENCE_COPY"), "Testaanvraag", false, List.of(), false);
    }

    static Model9Payload sampleModel9(Province p) {
        return new Model9Payload(p, null, "TRANSFEROR", new Model9Payload.Party("Janssens", "Marie", LocalDate.of(1990, 2, 3),
                "Brugge", "90.02.03-123.45", "Kerkplein", "1", null, "8000", "Brugge"), "SPORT_SHOOTER_LICENCE", "SSL-654321",
                LocalDate.now().plusYears(1), "B,D", samplePayload(p).weapons(), LocalDate.now(), "Gent", false, false);
    }

    static EfpPayload sampleEfp(Province p) {
        return new EfpPayload(p, null, "MODIFY", "BE-EFP-0001", LocalDate.now().plusYears(3), samplePayload(p).weapons(),
                java.util.List.of(), "Gent", LocalDate.now(), List.of("PHOTO", "ID_COPY", "LICENCE_COPIES"), null, false);
    }

}
