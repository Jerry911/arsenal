package com.pleysje.service;

import com.pleysje.domain.Enums.FormType;
import com.pleysje.domain.Province;
import com.pleysje.domain.ProvinceTemplate;
import com.pleysje.pdf.FillableBuilder;
import com.pleysje.pdf.FillableBuilder.FieldSpec;
import com.pleysje.repo.ProvinceTemplateRepository;
import java.io.IOException;
import java.io.InputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

/**
 * Official province forms shipped with Arsenal ({@code resources/forms/<form type>/<province>.json} plus the PDF).
 * <p>
 * On startup every bundled form is installed as the province's template, with a ready-made field mapping, unless an
 * administrator uploaded their own PDF or changed the mapping. Flat PDFs get their form fields added from the
 * positions in the JSON file. Administrators can still change everything and can reset to the bundled version.
 */
@Service
public class BundledForms {

    private static final Logger log = LoggerFactory.getLogger(BundledForms.class);
    static final String FORMAT = "arsenal-form-v1";

    /** The contents of one bundled form description. */
    public record Definition(String format, Province province, FormType formType, String version, String title,
                             String source, String pdf, String fileName, String authorityAddress,
                             Integer weaponsPerForm, String weaponPages, Float fontSize, List<FieldSpec> addFields,
                             Map<String, String> mapping) {
    }

    /** A loaded bundled form: the fillable PDF and a version that changes whenever the PDF or the JSON changes. */
    public record Bundled(Definition definition, byte[] pdf, String version) {
    }

    private final ProvinceTemplateRepository templates;
    private final JsonMapper json;
    private final Map<String, Bundled> forms = new LinkedHashMap<>();

    public BundledForms(ProvinceTemplateRepository templates, JsonMapper json) {
        this.templates = templates;
        this.json = json;
        load();
    }

    private void load() {
        try {
            Resource[] resources = new PathMatchingResourcePatternResolver().getResources("classpath*:forms/*/*.json");
            for (Resource r : resources) {
                try {
                    Bundled b = read(r);
                    forms.put(key(b.definition().province(), b.definition().formType()), b);
                } catch (Exception e) {
                    log.error("Bundled form {} could not be loaded: {}", r.getFilename(), e.getMessage());
                }
            }
        } catch (IOException e) {
            log.error("Bundled forms could not be listed: {}", e.getMessage());
        }
    }

    private Bundled read(Resource r) throws IOException {
        byte[] jsonBytes;
        try (InputStream in = r.getInputStream()) {
            jsonBytes = in.readAllBytes();
        }
        Definition d = json.readValue(jsonBytes, Definition.class);
        if (!FORMAT.equals(d.format())) {
            throw new IOException("unknown format " + d.format());
        }
        byte[] original;
        try (InputStream in = r.createRelative(d.pdf()).getInputStream()) {
            original = in.readAllBytes();
        }
        byte[] pdf = d.addFields() == null || d.addFields().isEmpty() ? original : FillableBuilder.addFields(original, d.addFields());
        if (d.fontSize() != null && d.fontSize() > 0) {
            pdf = FillableBuilder.fixAutoFontSize(pdf, d.fontSize());
        }
        return new Bundled(d, pdf, d.version() + "/" + hash(jsonBytes, original));
    }

    private static String hash(byte[]... parts) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            for (byte[] p : parts) {
                md.update(p);
            }
            return HexFormat.of().formatHex(md.digest()).substring(0, 10);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String key(Province p, FormType t) {
        return p.name() + "/" + t.name();
    }

    public Optional<Bundled> find(Province province, FormType type) {
        return Optional.ofNullable(forms.get(key(province, type)));
    }

    public List<Bundled> all() {
        return new ArrayList<>(forms.values());
    }

    /** Installs or updates the bundled forms in the database (see the class comment for the rules). */
    @EventListener(ApplicationReadyEvent.class)
    @Transactional
    public void install() {
        int installed = 0;
        for (Bundled b : forms.values()) {
            Definition d = b.definition();
            ProvinceTemplate t = templates.findByProvinceAndFormType(d.province(), d.formType()).orElse(null);
            if (t == null) {
                t = new ProvinceTemplate();
                t.province = d.province();
                t.formType = d.formType();
            } else if (t.customised || (t.pdf != null && t.bundledVersion == null)) {
                continue; // the administrator's own PDF or mapping
            } else if (b.version().equals(t.bundledVersion)) {
                continue; // up to date
            }
            apply(t, b);
            templates.save(t);
            installed++;
        }
        if (installed > 0) {
            log.info("Installed or updated {} bundled official form(s)", installed);
        }
    }

    /** Puts the bundled PDF and mapping on the template and marks it as not customised. Keeps a configured address. */
    public void apply(ProvinceTemplate t, Bundled b) {
        Definition d = b.definition();
        t.pdf = b.pdf();
        t.fileName = d.fileName() != null ? d.fileName() : d.pdf();
        t.mappingJson = json.writeValueAsString(d.mapping() == null ? Map.of() : d.mapping());
        t.weaponsPerForm = d.weaponsPerForm();
        t.weaponPages = d.weaponPages();
        t.bundledVersion = b.version();
        t.customised = false;
        if (t.authorityAddress == null || t.authorityAddress.isBlank()) {
            t.authorityAddress = d.authorityAddress();
        }
    }
}
