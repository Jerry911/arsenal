package com.pleysje.web;

import com.pleysje.domain.Enums.Model4Status;
import com.pleysje.domain.Province;
import com.pleysje.pdf.Model4Payload;
import com.pleysje.repo.ProvinceTemplateRepository;
import com.pleysje.security.CurrentUser;
import com.pleysje.service.Model4Service;
import com.pleysje.service.Model4Service.RequestSummary;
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
@RequestMapping("/api/model4")
public class Model4Controller {

    private final Model4Service service;
    private final ProvinceTemplateRepository templates;
    private final CurrentUser current;

    public Model4Controller(Model4Service service, ProvinceTemplateRepository templates, CurrentUser current) {
        this.service = service;
        this.templates = templates;
        this.current = current;
    }

    public record ProvinceInfo(String code, String nameNl, String nameFr, String formLanguage, boolean officialTemplate) {
    }

    @GetMapping("/provinces")
    public List<ProvinceInfo> provinces() {
        String lang = current.user().language;
        return Arrays.stream(Province.values()).map(p -> new ProvinceInfo(p.name(), p.nameNl(), p.nameFr(),
                p.formLanguage(lang), templates.findByProvince(p).map(t -> t.pdf != null).orElse(false))).toList();
    }

    @GetMapping("/requests")
    public List<RequestSummary> list() {
        return service.list(current.id());
    }

    @PostMapping("/requests")
    public RequestSummary create(@Valid @RequestBody Model4Payload payload) {
        return service.create(current.id(), payload);
    }

    @PutMapping("/requests/{id}")
    public RequestSummary update(@PathVariable Long id, @Valid @RequestBody Model4Payload payload) {
        return service.update(current.id(), id, payload);
    }

    @PatchMapping("/requests/{id}/status")
    public RequestSummary status(@PathVariable Long id, @RequestBody Map<String, String> body) {
        return service.setStatus(current.id(), id, Model4Status.valueOf(body.get("status")));
    }

    @DeleteMapping("/requests/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        service.delete(current.id(), id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/requests/{id}/pdf")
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
