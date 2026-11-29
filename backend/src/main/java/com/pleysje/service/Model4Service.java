package com.pleysje.service;

import com.pleysje.domain.Enums.LegalBasis;
import com.pleysje.domain.Enums.Model4Status;
import com.pleysje.domain.Enums.WeaponStatus;
import com.pleysje.domain.Model4Request;
import com.pleysje.domain.Province;
import com.pleysje.domain.ProvinceTemplate;
import com.pleysje.domain.User;
import com.pleysje.domain.Weapon;
import com.pleysje.pdf.BuiltInModel4Pdf;
import com.pleysje.pdf.Model4Data;
import com.pleysje.pdf.Model4Payload;
import com.pleysje.pdf.TemplateFiller;
import com.pleysje.repo.Model4RequestRepository;
import com.pleysje.repo.ProvinceTemplateRepository;
import com.pleysje.repo.UserRepository;
import com.pleysje.repo.WeaponRepository;
import com.pleysje.web.ApiException;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

@Service
public class Model4Service {

    private final Model4RequestRepository requests;
    private final ProvinceTemplateRepository templates;
    private final UserRepository users;
    private final WeaponRepository weapons;
    private final JsonMapper json;

    public Model4Service(Model4RequestRepository requests, ProvinceTemplateRepository templates,
                         UserRepository users, WeaponRepository weapons, JsonMapper json) {
        this.requests = requests;
        this.templates = templates;
        this.users = users;
        this.weapons = weapons;
        this.json = json;
    }

    public record RequestSummary(Long id, Province province, String reason, String status, int weaponCount,
                                 String firstWeapon, java.time.Instant createdAt, Model4Payload payload) {
    }

    public record PdfResult(byte[] bytes, String fileName, boolean official) {
    }

    /** Profile fields the form needs; the wizard shows which are still missing. */
    public static List<String> missingProfileFields(User u) {
        List<String> m = new ArrayList<>();
        if (u.birthDate == null) m.add("birthDate");
        if (blank(u.birthPlace)) m.add("birthPlace");
        if (blank(u.nationalNumber)) m.add("nationalNumber");
        if (blank(u.nationality)) m.add("nationality");
        if (blank(u.street)) m.add("street");
        if (blank(u.houseNumber)) m.add("houseNumber");
        if (blank(u.postalCode)) m.add("postalCode");
        if (blank(u.city)) m.add("city");
        if (blank(u.phone) && blank(u.mobile)) m.add("phone");
        return m;
    }

    private static boolean blank(String s) {
        return s == null || s.isBlank();
    }

    @Transactional(readOnly = true)
    public List<RequestSummary> list(Long ownerId) {
        return requests.findByOwnerIdOrderByCreatedAtDesc(ownerId).stream().map(this::summary).toList();
    }

    @Transactional
    public RequestSummary create(Long ownerId, Model4Payload p) {
        Model4Payload stored = linkInventory(ownerId, p);
        Model4Request r = new Model4Request();
        r.ownerId = ownerId;
        r.province = stored.province();
        r.reason = stored.reason();
        r.status = Model4Status.GENERATED;
        r.payloadJson = json.writeValueAsString(stored);
        return summary(requests.save(r));
    }

    @Transactional
    public RequestSummary update(Long ownerId, Long id, Model4Payload p) {
        Model4Request r = requests.findByIdAndOwnerId(id, ownerId).orElseThrow(ApiException::notFound);
        Model4Payload stored = linkInventory(ownerId, p);
        r.province = stored.province();
        r.reason = stored.reason();
        r.payloadJson = json.writeValueAsString(stored);
        return summary(requests.save(r));
    }

    @Transactional
    public RequestSummary setStatus(Long ownerId, Long id, Model4Status status) {
        Model4Request r = requests.findByIdAndOwnerId(id, ownerId).orElseThrow(ApiException::notFound);
        r.status = status;
        return summary(requests.save(r));
    }

    @Transactional
    public void delete(Long ownerId, Long id) {
        Model4Request r = requests.findByIdAndOwnerId(id, ownerId).orElseThrow(ApiException::notFound);
        requests.delete(r);
    }

    @Transactional(readOnly = true)
    public PdfResult pdf(Long ownerId, Long id, Boolean forceBuiltIn) {
        Model4Request r = requests.findByIdAndOwnerId(id, ownerId).orElseThrow(ApiException::notFound);
        User u = users.findById(ownerId).orElseThrow(ApiException::notFound);
        Model4Payload p = json.readValue(r.payloadJson, Model4Payload.class);
        String lang = p.language() != null && List.of("nl", "fr").contains(p.language())
                ? p.language() : p.province().formLanguage(u.language);
        Map<String, String> data = Model4Data.build(u, p, lang);
        ProvinceTemplate tpl = templates.findByProvince(p.province()).orElse(null);
        boolean builtIn = Boolean.TRUE.equals(forceBuiltIn) || p.builtInLayout() || tpl == null || tpl.pdf == null;
        String base = "model4-" + p.province().name().toLowerCase() + "-" + u.lastName.toLowerCase().replaceAll("[^a-z0-9]+", "-")
                + "-" + r.id + ".pdf";
        try {
            if (builtIn) {
                return new PdfResult(new BuiltInModel4Pdf().render(data, p, lang, tpl == null ? null : tpl.authorityAddress),
                        base, false);
            }
            Map<String, String> mapping = json.readValue(tpl.mappingJson, new TypeReference<Map<String, String>>() {
            });
            return new PdfResult(TemplateFiller.fill(tpl.pdf, mapping, data, false), base, true);
        } catch (IOException e) {
            throw new IllegalStateException("Could not generate PDF", e);
        }
    }

    /** Links wizard weapons to the inventory and optionally adds new ones as "applied". */
    private Model4Payload linkInventory(Long ownerId, Model4Payload p) {
        List<Model4Payload.WeaponItem> items = new ArrayList<>();
        for (Model4Payload.WeaponItem w : p.weapons()) {
            Long weaponId = w.weaponId();
            if (weaponId != null && weapons.findByIdAndOwnerId(weaponId, ownerId).isEmpty()) {
                weaponId = null; // never link someone else's weapon
            }
            if (weaponId == null && w.saveToInventory()) {
                Weapon nw = new Weapon();
                nw.ownerId = ownerId;
                nw.category = w.category();
                nw.actionType = w.actionType();
                nw.make = w.make();
                nw.model = w.model();
                nw.calibre = w.calibre();
                nw.serialNumber = w.serialNumber();
                nw.capacity = w.capacity();
                nw.barrelLengthMm = w.barrelLengthMm();
                nw.totalLengthMm = w.totalLengthMm();
                nw.status = WeaponStatus.APPLIED;
                nw.legalBasis = LegalBasis.MODEL4;
                nw.acquiredFrom = p.seller() == null ? null : p.seller().name();
                weaponId = weapons.save(nw).id;
            }
            items.add(new Model4Payload.WeaponItem(weaponId, w.category(), w.actionType(), w.make(), w.model(),
                    w.calibre(), w.serialNumber(), w.capacity(), w.barrelLengthMm(), w.totalLengthMm(), false));
        }
        return new Model4Payload(p.province(), p.language(), p.reason(), p.reasonDetails(), items, p.seller(),
                p.sportLicenceNumber(), p.sportLicenceExpiry(), p.clubName(), p.huntingPermitNumber(), p.place(),
                p.date(), p.attachments(), p.remarks(), p.builtInLayout());
    }

    private RequestSummary summary(Model4Request r) {
        Model4Payload p = json.readValue(r.payloadJson, Model4Payload.class);
        String first = p.weapons().isEmpty() ? "" : (p.weapons().getFirst().make() + " "
                + (p.weapons().getFirst().model() == null ? "" : p.weapons().getFirst().model())).trim();
        return new RequestSummary(r.id, r.province, r.reason.name(), r.status.name(), p.weapons().size(), first,
                r.createdAt, p);
    }
}
