package com.pleysje.web;

import com.pleysje.domain.Enums.Model4Status;
import com.pleysje.domain.Province;
import com.pleysje.pdf.Model4Payload;
import com.pleysje.repo.ProvinceTemplateRepository;
import com.pleysje.security.CurrentUser;
import com.pleysje.domain.Enums.FormType;
import com.pleysje.pdf.EfpPayload;
import com.pleysje.pdf.Model9Payload;
import com.pleysje.service.FormService;
import com.pleysje.service.FormService.RequestSummary;
import jakarta.validation.Valid;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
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

@RestController
@RequestMapping("/api")
public class Model4Controller {

    private final FormService service;
    private final ProvinceTemplateRepository templates;
    private final CurrentUser current;

    public Model4Controller(FormService service, ProvinceTemplateRepository templates, CurrentUser current) {
        this.service = service;
        this.templates = templates;
        this.current = current;
    }

    public record ProvinceInfo(String code, String nameNl, String nameFr, String formLanguage, boolean officialTemplate,
                               boolean officialModel9, boolean officialEfp) {
    }

    @GetMapping({"/model4/provinces", "/forms/provinces"})
    public List<ProvinceInfo> provinces() {
        String lang = current.user().language;
        return Arrays.stream(Province.values()).map(p -> new ProvinceInfo(p.name(), p.nameNl(), p.nameFr(),
                p.formLanguage(lang), official(p, FormType.MODEL4), official(p, FormType.MODEL9), official(p, FormType.EFP))).toList();
    }

    private boolean official(Province p, FormType t) {
        return templates.findByProvinceAndFormType(p, t).map(x -> x.pdf != null).orElse(false);
    }

    // ---- Model 9 and European firearms pass ----

    @GetMapping("/forms/{type}/requests")
    public List<RequestSummary> listForms(@PathVariable FormType type) {
        return service.list(current.id(), type);
    }

    @PostMapping("/forms/MODEL9/requests")
    public RequestSummary createModel9(@Valid @RequestBody Model9Payload payload) {
        return service.createModel9(current.id(), payload);
    }

    @PostMapping("/forms/EFP/requests")
    public RequestSummary createEfp(@Valid @RequestBody EfpPayload payload) {
        return service.createEfp(current.id(), payload);
    }

    @GetMapping("/model4/requests")
    public List<RequestSummary> list() {
        return service.list(current.id(), FormType.MODEL4);
    }

    @PostMapping("/model4/requests")
    public RequestSummary create(@Valid @RequestBody Model4Payload payload) {
        return service.createModel4(current.id(), payload);
    }

    @PutMapping("/model4/requests/{id}")
    public RequestSummary update(@PathVariable Long id, @Valid @RequestBody Model4Payload payload) {
        return service.updateModel4(current.id(), id, payload);
    }

    @PatchMapping({"/model4/requests/{id}/status", "/forms/requests/{id}/status"})
    public RequestSummary status(@PathVariable Long id, @RequestBody Map<String, String> body) {
        return service.setStatus(current.id(), id, Model4Status.valueOf(body.get("status")));
    }

    @DeleteMapping({"/model4/requests/{id}", "/forms/requests/{id}"})
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        service.delete(current.id(), id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping({"/model4/requests/{id}/pdf", "/forms/requests/{id}/pdf"})
    public ResponseEntity<byte[]> pdf(@PathVariable Long id, @RequestParam(required = false) Boolean builtIn,
                                      @RequestParam(defaultValue = "false") boolean download) {
        var r = service.pdf(current.id(), id, builtIn);
        ContentDisposition cd = (download ? ContentDisposition.attachment() : ContentDisposition.inline())
                .filename(r.fileName()).build();
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, cd.toString())
                .header("X-Arsenal-Official-Template", String.valueOf(r.official()))
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .body(r.bytes());
    }
}
