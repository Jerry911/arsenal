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
import com.pleysje.pdf.SampleData;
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
    private final com.pleysje.service.BundledForms bundled;
    private final com.pleysje.service.FormService forms;

    public AdminController(UserRepository users, UserService userService, SettingsService settings,
                           ProvinceTemplateRepository templates, CurrentUser current, JsonMapper json,
                           com.pleysje.service.BundledForms bundled, com.pleysje.service.FormService forms) {
        this.bundled = bundled;
        this.forms = forms;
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
                                  int fieldCount, int mappedCount, String authorityAddress, boolean bundled,
                                  boolean customised, boolean bundledAvailable) {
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
                    t == null ? null : t.updatedAt, fields, mapped, t == null ? null : t.authorityAddress,
                    t != null && t.pdf != null && t.bundledVersion != null, t != null && t.customised,
                    bundled.find(p, form).isPresent());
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
        out.put("weaponsPerForm", t == null ? null : t.weaponsPerForm);
        out.put("weaponPages", t == null ? null : t.weaponPages);
        var b = bundled.find(province, form);
        out.put("bundled", t != null && t.pdf != null && t.bundledVersion != null);
        out.put("customised", t != null && t.customised);
        out.put("bundledAvailable", b.isPresent());
        out.put("bundledTitle", b.map(x -> x.definition().title()).orElse(null));
        out.put("bundledSource", b.map(x -> x.definition().source()).orElse(null));
        out.put("bundledVersion", b.map(x -> x.definition().version()).orElse(null));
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
        t.bundledVersion = null;
        t.customised = true;
        templates.save(t);
        return template(province, form);
    }

    public record TemplateUpdate(Map<String, String> mapping, String authorityAddress, Integer weaponsPerForm,
                                 String weaponPages) {
    }

    @PutMapping("/templates/{province}")
    @Transactional
    public Map<String, Object> saveTemplate(@PathVariable Province province, @RequestParam(defaultValue = "MODEL4") FormType form,
                                            @RequestBody TemplateUpdate req) throws IOException {
        ProvinceTemplate t = templates.findByProvinceAndFormType(province, form).orElseGet(ProvinceTemplate::new);
        t.province = province;
        t.formType = form;
        if (req.mapping() != null) {
            String newMapping = json.writeValueAsString(req.mapping());
            if (!newMapping.equals(json.writeValueAsString(mapping(t)))) {
                t.customised = true; // keep the administrator's mapping when a newer bundled form ships
            }
            t.mappingJson = newMapping;
        }
        if (req.weaponPages() != null && !req.weaponPages().isBlank()) {
            try {
                TemplateFiller.pages(req.weaponPages());
            } catch (IllegalArgumentException e) {
                throw ApiException.bad("pages_invalid", "Use page numbers like 2 or 4-9");
            }
        }
        Integer perForm = req.weaponsPerForm() == null || req.weaponsPerForm() < 1 ? null : req.weaponsPerForm();
        String pages = blank(req.weaponPages());
        if (!java.util.Objects.equals(perForm, t.weaponsPerForm) || !java.util.Objects.equals(pages, t.weaponPages)) {
            t.customised = true;
        }
        t.weaponsPerForm = perForm;
        t.weaponPages = pages;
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
            t.bundledVersion = null;
            t.weaponsPerForm = null;
            t.weaponPages = null;
            t.customised = true; // the administrator chose the built-in layout: do not reinstall the bundled form
            templates.save(t);
        });
        return template(province, form);
    }

    /** Back to the official form and mapping that ship with Arsenal. */
    @PostMapping("/templates/{province}/reset")
    @Transactional
    public Map<String, Object> resetToBundled(@PathVariable Province province, @RequestParam(defaultValue = "MODEL4") FormType form)
            throws IOException {
        var b = bundled.find(province, form).orElseThrow(ApiException::notFound);
        ProvinceTemplate t = templates.findByProvinceAndFormType(province, form).orElseGet(ProvinceTemplate::new);
        t.province = province;
        t.formType = form;
        bundled.apply(t, b);
        templates.save(t);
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
        out.put("weaponsPerForm", t.weaponsPerForm);
        out.put("weaponPages", t.weaponPages);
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
            case MODEL9 -> FormData.model9(SampleData.user(), SampleData.model9(province), SampleData.model4(province).weapons().getFirst(), lang);
            case EFP -> FormData.efp(SampleData.user(), SampleData.efp(province), lang);
            default -> Model4Data.build(SampleData.user(), SampleData.model4(province), lang);
        };
        byte[] pdf = form == FormType.MODEL4
                ? forms.fillModel4Template(t, SampleData.user(), SampleData.model4(province), lang, null, SampleData.inventory(), SampleData.cohabitants())
                : TemplateFiller.fill(t.pdf, mapping(t), data, false);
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
}
