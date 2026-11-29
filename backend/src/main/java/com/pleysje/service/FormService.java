package com.pleysje.service;

import com.pleysje.domain.Enums.FormType;
import com.pleysje.domain.Enums.LegalBasis;
import com.pleysje.domain.Enums.Model4Status;
import com.pleysje.domain.Enums.WeaponStatus;
import com.pleysje.domain.HouseholdMember;
import com.pleysje.domain.Model4Request;
import com.pleysje.domain.Province;
import com.pleysje.domain.ProvinceTemplate;
import com.pleysje.domain.User;
import com.pleysje.domain.Weapon;
import com.pleysje.pdf.BuiltInModel4Pdf;
import com.pleysje.pdf.CohabitantPdf;
import com.pleysje.pdf.EfpPayload;
import com.pleysje.pdf.EfpPdf;
import com.pleysje.pdf.FormData;
import com.pleysje.pdf.Model4Data;
import com.pleysje.pdf.Model4Payload;
import com.pleysje.pdf.Model4Payload.WeaponItem;
import com.pleysje.pdf.Model9Payload;
import com.pleysje.pdf.Model9Pdf;
import com.pleysje.pdf.TemplateFiller;
import com.pleysje.repo.HouseholdMemberRepository;
import com.pleysje.repo.Model4RequestRepository;
import com.pleysje.repo.ProvinceTemplateRepository;
import com.pleysje.repo.UserRepository;
import com.pleysje.repo.WeaponRepository;
import com.pleysje.web.ApiException;
import java.io.IOException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Model 4, Model 9 and European firearms pass requests: storage and PDF generation. */
@Service
public class FormService {

    private final Model4RequestRepository requests;
    private final ProvinceTemplateRepository templates;
    private final UserRepository users;
    private final WeaponRepository weapons;
    private final HouseholdMemberRepository household;
    private final JsonMapper json;

    public FormService(Model4RequestRepository requests, ProvinceTemplateRepository templates, UserRepository users,
                       WeaponRepository weapons, HouseholdMemberRepository household, JsonMapper json) {
        this.requests = requests;
        this.templates = templates;
        this.users = users;
        this.weapons = weapons;
        this.household = household;
        this.json = json;
    }

    public record RequestSummary(Long id, FormType formType, Province province, String reason, String status,
                                 int weaponCount, String firstWeapon, Instant createdAt, JsonNode payload) {
    }

    public record PdfResult(byte[] bytes, String fileName, boolean official) {
    }

    /** Profile fields the forms need; the wizards show which are still missing. */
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
    public List<RequestSummary> list(Long ownerId, FormType type) {
        return requests.findByOwnerIdOrderByCreatedAtDesc(ownerId).stream()
                .filter(r -> (r.formType == null ? FormType.MODEL4 : r.formType) == type).map(this::summary).toList();
    }

    // ---------------- create ----------------

    @Transactional
    public RequestSummary createModel4(Long ownerId, Model4Payload p) {
        Model4Payload stored = linkInventory(ownerId, p);
        return summary(save(new Model4Request(), ownerId, FormType.MODEL4, stored.province(), stored.reason().name(), stored));
    }

    @Transactional
    public RequestSummary updateModel4(Long ownerId, Long id, Model4Payload p) {
        Model4Request r = own(ownerId, id);
        Model4Payload stored = linkInventory(ownerId, p);
        return summary(save(r, ownerId, FormType.MODEL4, stored.province(), stored.reason().name(), stored));
    }

    @Transactional
    public RequestSummary createModel9(Long ownerId, Model9Payload p) {
        List<WeaponItem> items = new ArrayList<>();
        String other = (blankToEmpty(p.otherParty().firstName()) + " " + blankToEmpty(p.otherParty().lastName())).trim();
        LocalDate date = p.transferDate() == null ? LocalDate.now() : p.transferDate();
        for (WeaponItem w : p.weapons()) {
            Long weaponId = w.weaponId() != null && weapons.findByIdAndOwnerId(w.weaponId(), ownerId).isPresent() ? w.weaponId() : null;
            if (p.updateInventory()) {
                if (p.iAmTransferor() && weaponId != null) {
                    Weapon existing = weapons.findById(weaponId).orElseThrow();
                    existing.status = WeaponStatus.DISPOSED;
                    existing.disposedOn = date;
                    existing.disposedTo = other;
                    weapons.save(existing);
                } else if (!p.iAmTransferor() && weaponId == null) {
                    Weapon nw = newWeapon(ownerId, w);
                    nw.status = WeaponStatus.OWNED;
                    nw.legalBasis = "HUNTING_PERMIT".equals(p.acquirerLicenceType()) ? LegalBasis.HUNTING_PERMIT : LegalBasis.SPORT_SHOOTER_LICENCE;
                    nw.acquiredOn = date;
                    nw.acquiredFrom = other;
                    weaponId = weapons.save(nw).id;
                }
            }
            items.add(copy(w, weaponId));
        }
        Model9Payload stored = new Model9Payload(p.province(), p.language(), p.role(), p.otherParty(), p.acquirerLicenceType(),
                p.acquirerLicenceNumber(), p.acquirerLicenceExpiry(), p.acquirerCategories(), items, p.transferDate(), p.place(),
                false, p.signApplicant());
        return summary(save(new Model4Request(), ownerId, FormType.MODEL9, p.province(), p.role(), stored));
    }

    @Transactional
    public RequestSummary createEfp(Long ownerId, EfpPayload p) {
        return summary(save(new Model4Request(), ownerId, FormType.EFP, p.province(), p.requestType(), p));
    }

    private Model4Request save(Model4Request r, Long ownerId, FormType type, Province province, String reason, Object payload) {
        r.ownerId = ownerId;
        r.formType = type;
        r.province = province;
        r.reason = type == FormType.MODEL4 ? com.pleysje.domain.Enums.Model4Reason.valueOf(reason) : null;
        if (r.status == null || r.status == Model4Status.DRAFT) {
            r.status = Model4Status.GENERATED;
        }
        r.payloadJson = json.writeValueAsString(payload);
        return requests.save(r);
    }

    @Transactional
    public RequestSummary setStatus(Long ownerId, Long id, Model4Status status) {
        Model4Request r = own(ownerId, id);
        r.status = status;
        return summary(requests.save(r));
    }

    @Transactional
    public void delete(Long ownerId, Long id) {
        requests.delete(own(ownerId, id));
    }

    private Model4Request own(Long ownerId, Long id) {
        return requests.findByIdAndOwnerId(id, ownerId).orElseThrow(ApiException::notFound);
    }

    // ---------------- PDF ----------------

    @Transactional(readOnly = true)
    public PdfResult pdf(Long ownerId, Long id, Boolean forceBuiltIn) {
        Model4Request r = own(ownerId, id);
        User u = users.findById(ownerId).orElseThrow(ApiException::notFound);
        FormType type = r.formType == null ? FormType.MODEL4 : r.formType;
        String name = u.lastName.toLowerCase().replaceAll("[^a-z0-9]+", "-");
        try {
            return switch (type) {
                case MODEL4 -> model4Pdf(u, r, json.readValue(r.payloadJson, Model4Payload.class), Boolean.TRUE.equals(forceBuiltIn), name);
                case MODEL9 -> model9Pdf(u, r, json.readValue(r.payloadJson, Model9Payload.class), Boolean.TRUE.equals(forceBuiltIn), name);
                case EFP -> efpPdf(u, r, json.readValue(r.payloadJson, EfpPayload.class), Boolean.TRUE.equals(forceBuiltIn), name);
                case COHABITANT -> throw ApiException.notFound();
            };
        } catch (IOException e) {
            throw new IllegalStateException("Could not generate PDF", e);
        }
    }

    private String lang(String requested, Province province, User u) {
        return requested != null && List.of("nl", "fr").contains(requested) ? requested : province.formLanguage(u.language);
    }

    private PdfResult model4Pdf(User u, Model4Request r, Model4Payload p, boolean force, String name) throws IOException {
        String lang = lang(p.language(), p.province(), u);
        Map<String, String> data = Model4Data.build(u, p, lang);
        byte[] signature = p.signApplicant() ? u.signature : null;
        ProvinceTemplate tpl = templates.findByProvinceAndFormType(p.province(), FormType.MODEL4).orElse(null);
        boolean builtIn = force || p.builtInLayout() || tpl == null || tpl.pdf == null;
        List<byte[]> parts = new ArrayList<>();
        parts.add(builtIn
                ? new BuiltInModel4Pdf().render(data, p, lang, tpl == null ? null : tpl.authorityAddress, signature)
                : fillModel4Template(tpl, u, p, lang, signature, otherWeapons(u.id, p), cohabitants(u.id, p)));
        byte[] cohabitants = cohabitantPdf(u, p, lang, data);
        if (cohabitants != null) {
            parts.add(cohabitants);
        }
        return new PdfResult(TemplateFiller.merge(parts),
                "model4-" + p.province().name().toLowerCase() + "-" + name + "-" + r.id + ".pdf", !builtIn);
    }

    /**
     * Fills an official Model 4 form. When the request has more weapons than fit on one copy, the weapon pages are
     * repeated for every further group of weapons (the copies are then flattened, as their fields share names).
     */
    public byte[] fillModel4Template(ProvinceTemplate tpl, User u, Model4Payload p, String lang, byte[] signature,
                                     List<Weapon> otherWeapons, List<HouseholdMember> cohabitants) throws IOException {
        Map<String, String> mapping = mapping(tpl);
        Map<String, byte[]> images = new HashMap<>();
        if (signature != null) {
            images.put(Model4Data.SIGNATURE_IMAGE, signature);
        }
        int perForm = tpl.weaponsPerForm == null || tpl.weaponsPerForm < 1 ? Integer.MAX_VALUE : tpl.weaponsPerForm;
        List<WeaponItem> all = p.weapons();
        List<List<WeaponItem>> groups = new ArrayList<>();
        for (int i = 0; i < Math.max(1, all.size()); i += perForm) {
            groups.add(all.isEmpty() ? List.of() : all.subList(i, Math.min(all.size(), i + perForm)));
        }
        List<byte[]> copies = new ArrayList<>();
        for (List<WeaponItem> group : groups) {
            Map<String, String> data = Model4Data.build(u, p.withWeapons(group), lang);
            data.put("weapons.count", String.valueOf(all.size()));
            Model4Data.inventory(data, otherWeapons, lang);
            Model4Data.cohabitants(data, cohabitants);
            copies.add(TemplateFiller.fill(tpl.pdf, mapping, data, groups.size() > 1, images));
        }
        return copies.size() == 1 ? copies.getFirst() : TemplateFiller.repeatPages(copies, TemplateFiller.pages(tpl.weaponPages));
    }

    /** Owned weapons that are not part of this request (official forms list them as "other weapons at this address"). */
    private List<Weapon> otherWeapons(Long ownerId, Model4Payload p) {
        List<Long> requested = p.weapons().stream().map(WeaponItem::weaponId).filter(java.util.Objects::nonNull).toList();
        return weapons.findByOwnerIdOrderByMakeAscModelAsc(ownerId).stream()
                .filter(w -> w.status == WeaponStatus.OWNED && !requested.contains(w.id))
                .toList();
    }

    private List<HouseholdMember> cohabitants(Long ownerId, Model4Payload p) {
        if (p.cohabitantIds() == null) {
            return List.of();
        }
        return p.cohabitantIds().stream().map(id -> household.findByIdAndOwnerId(id, ownerId).orElse(null))
                .filter(java.util.Objects::nonNull).toList();
    }

    private byte[] cohabitantPdf(User u, Model4Payload p, String lang, Map<String, String> data) throws IOException {
        if (p.cohabitantIds() == null || p.cohabitantIds().isEmpty()) {
            return null;
        }
        DateTimeFormatter f = DateTimeFormatter.ofPattern("dd/MM/yyyy");
        List<CohabitantPdf.Person> people = new ArrayList<>();
        for (Long id : p.cohabitantIds()) {
            HouseholdMember m = household.findByIdAndOwnerId(id, u.id).orElse(null);
            if (m != null) {
                people.add(new CohabitantPdf.Person(m.fullName(), m.birthPlace,
                        m.birthDate == null ? null : m.birthDate.format(f), m.nationalNumber, m.signature));
            }
        }
        if (people.isEmpty()) {
            return null;
        }
        String weaponsText = String.join(", ", p.weapons().stream().map(w -> Model4Data.join(" ", w.make(), w.model(),
                w.calibre() == null ? null : "(" + w.calibre() + ")")).toList());
        return new CohabitantPdf().render(lang, u.fullName(), data.get("applicant.address"), p.weapons().size(), weaponsText,
                data.get("sign.place"), data.get("sign.date"), people);
    }

    private PdfResult model9Pdf(User u, Model4Request r, Model9Payload p, boolean force, String name) throws IOException {
        String lang = lang(p.language(), p.province(), u);
        byte[] signature = p.signApplicant() ? u.signature : null;
        ProvinceTemplate tpl = templates.findByProvinceAndFormType(p.province(), FormType.MODEL9).orElse(null);
        boolean builtIn = force || tpl == null || tpl.pdf == null;
        List<Map<String, String>> perWeapon = p.weapons().stream().map(w -> FormData.model9(u, p, w, lang)).toList();
        byte[] bytes;
        if (builtIn) {
            bytes = new Model9Pdf().render(perWeapon, lang, p.iAmTransferor() ? signature : null, p.iAmTransferor() ? null : signature);
        } else {
            List<byte[]> parts = new ArrayList<>();
            for (Map<String, String> d : perWeapon) {
                parts.add(fillTemplate(tpl, d, signature));
            }
            bytes = TemplateFiller.merge(parts);
        }
        return new PdfResult(bytes, "model9-" + name + "-" + r.id + ".pdf", !builtIn);
    }

    private PdfResult efpPdf(User u, Model4Request r, EfpPayload p, boolean force, String name) throws IOException {
        String lang = lang(p.language(), p.province(), u);
        byte[] signature = p.signApplicant() ? u.signature : null;
        Map<String, String> data = FormData.efp(u, p, lang);
        ProvinceTemplate tpl = templates.findByProvinceAndFormType(p.province(), FormType.EFP).orElse(null);
        boolean builtIn = force || tpl == null || tpl.pdf == null;
        ProvinceTemplate addr = tpl != null ? tpl : templates.findByProvinceAndFormType(p.province(), FormType.MODEL4).orElse(null);
        byte[] bytes = builtIn
                ? new EfpPdf().render(data, p, lang, addr == null ? null : addr.authorityAddress, signature)
                : fillTemplate(tpl, data, signature);
        return new PdfResult(bytes, "europese-vuurwapenpas-" + name + "-" + r.id + ".pdf", !builtIn);
    }

    private Map<String, String> mapping(ProvinceTemplate tpl) {
        return json.readValue(tpl.mappingJson == null ? "{}" : tpl.mappingJson, new TypeReference<Map<String, String>>() {
        });
    }

    private byte[] fillTemplate(ProvinceTemplate tpl, Map<String, String> data, byte[] signature) throws IOException {
        Map<String, String> mapping = mapping(tpl);
        Map<String, byte[]> images = new HashMap<>();
        if (signature != null) {
            images.put(Model4Data.SIGNATURE_IMAGE, signature);
        }
        return TemplateFiller.fill(tpl.pdf, mapping, data, false, images);
    }

    // ---------------- helpers ----------------

    /** Links Model 4 weapons to the inventory and optionally adds new ones as "applied". */
    private Model4Payload linkInventory(Long ownerId, Model4Payload p) {
        List<WeaponItem> items = new ArrayList<>();
        for (WeaponItem w : p.weapons()) {
            Long weaponId = w.weaponId();
            if (weaponId != null && weapons.findByIdAndOwnerId(weaponId, ownerId).isEmpty()) {
                weaponId = null; // never link someone else's weapon
            }
            if (weaponId == null && w.saveToInventory()) {
                Weapon nw = newWeapon(ownerId, w);
                nw.status = WeaponStatus.APPLIED;
                nw.legalBasis = LegalBasis.MODEL4;
                nw.acquiredFrom = p.seller() == null ? null : p.seller().name();
                weaponId = weapons.save(nw).id;
            }
            items.add(copy(w, weaponId));
        }
        List<Long> cohabitants = p.cohabitantIds() == null ? List.of()
                : p.cohabitantIds().stream().filter(id -> household.findByIdAndOwnerId(id, ownerId).isPresent()).toList();
        return new Model4Payload(p.province(), p.language(), p.reason(), p.reasonDetails(), items, p.seller(),
                p.sportLicenceNumber(), p.sportLicenceExpiry(), p.clubName(), p.huntingPermitNumber(), p.place(),
                p.date(), p.attachments(), p.remarks(), p.builtInLayout(), cohabitants, p.signApplicant());
    }

    private static Weapon newWeapon(Long ownerId, WeaponItem w) {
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
        return nw;
    }

    private static WeaponItem copy(WeaponItem w, Long weaponId) {
        return new WeaponItem(weaponId, w.category(), w.actionType(), w.make(), w.model(), w.calibre(), w.serialNumber(),
                w.capacity(), w.barrelLengthMm(), w.totalLengthMm(), false);
    }

    private static String blankToEmpty(String s) {
        return s == null ? "" : s;
    }

    private RequestSummary summary(Model4Request r) {
        JsonNode payload = json.readTree(r.payloadJson);
        JsonNode list = payload.has("weapons") ? payload.get("weapons") : payload.get("add");
        int count = 0;
        String first = "";
        if (list != null && list.isArray()) {
            count = list.size();
            if (count > 0) {
                JsonNode w = list.get(0);
                first = (w.path("make").asString("") + " " + w.path("model").asString("")).trim();
            }
        }
        if (payload.has("remove") && payload.get("remove").isArray()) {
            count += payload.get("remove").size();
        }
        return new RequestSummary(r.id, r.formType == null ? FormType.MODEL4 : r.formType, r.province,
                r.reason == null ? payload.path("role").asString(payload.path("requestType").asString("")) : r.reason.name(),
                r.status.name(), count, first, r.createdAt, payload);
    }
}
