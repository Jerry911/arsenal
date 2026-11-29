package com.pleysje.service;

import com.pleysje.domain.Ammo;
import com.pleysje.domain.Attachment;
import com.pleysje.domain.Enums.AttachmentKind;
import com.pleysje.domain.Enums.FormType;
import com.pleysje.domain.Enums.Model4Reason;
import com.pleysje.domain.Enums.Model4Status;
import com.pleysje.domain.HouseholdMember;
import com.pleysje.domain.Licence;
import com.pleysje.domain.Model4Request;
import com.pleysje.domain.Province;
import com.pleysje.domain.ReloadComponent;
import com.pleysje.domain.ReloadRecipe;
import com.pleysje.domain.ShootingSession;
import com.pleysje.domain.User;
import com.pleysje.domain.Weapon;
import com.pleysje.repo.AmmoRepository;
import com.pleysje.repo.AttachmentRepository;
import com.pleysje.repo.HouseholdMemberRepository;
import com.pleysje.repo.LicenceRepository;
import com.pleysje.repo.Model4RequestRepository;
import com.pleysje.repo.ReloadComponentRepository;
import com.pleysje.repo.ReloadRecipeRepository;
import com.pleysje.repo.ShootingSessionRepository;
import com.pleysje.repo.UserRepository;
import com.pleysje.repo.WeaponRepository;
import com.pleysje.web.ApiException;
import com.pleysje.web.Dtos.LicenceDto;
import com.pleysje.web.Dtos.WeaponDto;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.Base64;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Complete export of a user's data as a ZIP (data.json + photos/documents), and import of such a ZIP into
 * another Arsenal installation: moving to a new computer or server needs nothing else.
 */
@Service
public class TransferService {

    private static final long MAX_ZIP = 500L * 1024 * 1024;

    private final GdprService gdpr;
    private final UserRepository users;
    private final WeaponRepository weapons;
    private final LicenceRepository licences;
    private final HouseholdMemberRepository household;
    private final AmmoRepository ammo;
    private final ReloadComponentRepository components;
    private final ReloadRecipeRepository recipes;
    private final ShootingSessionRepository sessions;
    private final Model4RequestRepository forms;
    private final AttachmentRepository attachments;
    private final JsonMapper json;

    public TransferService(GdprService gdpr, UserRepository users, WeaponRepository weapons, LicenceRepository licences,
                           HouseholdMemberRepository household, AmmoRepository ammo, ReloadComponentRepository components,
                           ReloadRecipeRepository recipes, ShootingSessionRepository sessions, Model4RequestRepository forms,
                           AttachmentRepository attachments, JsonMapper json) {
        this.gdpr = gdpr;
        this.users = users;
        this.weapons = weapons;
        this.licences = licences;
        this.household = household;
        this.ammo = ammo;
        this.components = components;
        this.recipes = recipes;
        this.sessions = sessions;
        this.forms = forms;
        this.attachments = attachments;
        this.json = json;
    }

    @Transactional(readOnly = true)
    public byte[] exportZip(Long userId) throws IOException {
        User u = users.findById(userId).orElseThrow(ApiException::notFound);
        Map<String, Object> data = new LinkedHashMap<>(gdpr.export(userId));
        Map<String, String> signatures = new LinkedHashMap<>();
        if (u.signature != null) {
            signatures.put("me", Base64.getEncoder().encodeToString(u.signature));
        }
        household.findByOwnerIdOrderByLastNameAscFirstNameAsc(userId).forEach(m -> {
            if (m.signature != null) {
                signatures.put("household-" + m.id, Base64.getEncoder().encodeToString(m.signature));
            }
        });
        data.put("signatures", signatures);
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(bytes)) {
            zip.putNextEntry(new ZipEntry("data.json"));
            zip.write(json.writerWithDefaultPrettyPrinter().writeValueAsBytes(data));
            zip.closeEntry();
            for (AttachmentRepository.Meta m : attachments.forOwner(userId)) {
                if (m.kind() == AttachmentKind.LINK) {
                    continue;
                }
                Attachment a = attachments.findById(m.id()).orElseThrow();
                zip.putNextEntry(new ZipEntry("files/" + m.id() + "-" + Uploads.safeFileName(m.fileName())));
                zip.write(a.content);
                zip.closeEntry();
            }
            zip.putNextEntry(new ZipEntry("README.txt"));
            zip.write(("Arsenal export - all your personal data.\n\n"
                    + "data.json   everything you entered (profile, weapons, licences, documents, ammunition, shooting log, ...)\n"
                    + "files/      your photos and documents\n\n"
                    + "Import this file in another Arsenal installation under My details > Import, to move your data.\n"
                    + "This file is NOT encrypted: keep it somewhere safe.\n").getBytes(StandardCharsets.UTF_8));
            zip.closeEntry();
        }
        return bytes.toByteArray();
    }

    public record ImportResult(int weapons, int licences, int household, int ammunition, int components, int recipes,
                               int sessions, int forms, int files) {
    }

    @Transactional
    public ImportResult importZip(Long userId, byte[] zipBytes) throws IOException {
        if (zipBytes.length > MAX_ZIP) {
            throw ApiException.bad("import_too_large", "Export too large");
        }
        JsonNode data = null;
        Map<Long, byte[]> files = new HashMap<>();
        long total = 0;
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(zipBytes))) {
            ZipEntry e;
            while ((e = zip.getNextEntry()) != null) {
                byte[] content = zip.readNBytes((int) Math.min(MAX_ZIP, Integer.MAX_VALUE - 8));
                total += content.length;
                if (total > MAX_ZIP) {
                    throw ApiException.bad("import_too_large", "Export too large");
                }
                String name = e.getName();
                if (name.equals("data.json")) {
                    data = json.readTree(content);
                } else if (name.startsWith("files/")) {
                    String rest = name.substring(6);
                    int dash = rest.indexOf('-');
                    if (dash > 0 && rest.substring(0, dash).matches("\\d+")) {
                        files.put(Long.parseLong(rest.substring(0, dash)), content);
                    }
                }
            }
        }
        if (data == null || !data.path("format").asString("").startsWith("arsenal-export")) {
            throw ApiException.bad("import_invalid", "This is not an Arsenal export");
        }
        User me = users.findById(userId).orElseThrow();
        importProfile(me, data.path("profile"), data.path("signatures").path("me"));

        Map<Long, Long> weaponIds = new HashMap<>();
        int nw = 0;
        for (JsonNode n : data.path("weapons")) {
            WeaponDto dto = json.treeToValue(n, WeaponDto.class);
            Weapon w = new Weapon();
            w.ownerId = userId;
            dto.applyTo(w);
            weaponIds.put(dto.id(), weapons.save(w).id);
            nw++;
        }
        Map<Long, Long> licenceIds = new HashMap<>();
        int nl = 0;
        for (JsonNode n : data.path("licences")) {
            LicenceDto dto = json.treeToValue(n, LicenceDto.class);
            Licence l = new Licence();
            l.ownerId = userId;
            dto.applyTo(l);
            l.weaponId = dto.weaponId() == null ? null : weaponIds.get(dto.weaponId());
            licenceIds.put(dto.id(), licences.save(l).id);
            nl++;
        }
        Map<Long, Long> householdIds = new HashMap<>();
        int nh = 0;
        for (JsonNode n : data.path("household")) {
            HouseholdMember m = new HouseholdMember();
            m.ownerId = userId;
            m.firstName = n.path("firstName").asString("");
            m.lastName = n.path("lastName").asString("");
            m.relationship = text(n, "relationship");
            m.birthDate = date(n, "birthDate");
            m.birthPlace = text(n, "birthPlace");
            m.nationalNumber = text(n, "nationalNumber");
            String sig = data.path("signatures").path("household-" + n.path("id").asLong()).asString(null);
            m.signature = sig == null ? null : Base64.getDecoder().decode(sig);
            householdIds.put(n.path("id").asLong(), household.save(m).id);
            nh++;
        }
        Map<Long, Long> ammoIds = new HashMap<>();
        int na = 0;
        for (JsonNode n : data.path("ammunition")) {
            Ammo a = json.treeToValue(n, Ammo.class);
            Long old = a.id;
            a.id = null;
            a.ownerId = userId;
            a.recipeId = null;
            ammoIds.put(old, ammo.save(a).id);
            na++;
        }
        int nc = 0;
        for (JsonNode n : data.path("reloadingComponents")) {
            ReloadComponent c = json.treeToValue(n, ReloadComponent.class);
            c.id = null;
            c.ownerId = userId;
            components.save(c);
            nc++;
        }
        int nr = 0;
        for (JsonNode n : data.path("reloadingRecipes")) {
            ReloadRecipe r = json.treeToValue(n, ReloadRecipe.class);
            r.id = null;
            r.ownerId = userId;
            r.weaponId = r.weaponId == null ? null : weaponIds.get(r.weaponId);
            recipes.save(r);
            nr++;
        }
        int ns = 0;
        for (JsonNode n : data.path("shootingLog")) {
            ShootingSession s = json.treeToValue(n, ShootingSession.class);
            s.id = null;
            s.ownerId = userId;
            s.checkInId = null;
            s.weaponId = s.weaponId == null ? null : weaponIds.get(s.weaponId);
            s.ammoId = s.ammoId == null ? null : ammoIds.get(s.ammoId);
            sessions.save(s);
            ns++;
        }
        int nf = 0;
        for (JsonNode n : data.path("model4Requests")) {
            Model4Request r = new Model4Request();
            r.ownerId = userId;
            r.formType = n.hasNonNull("formType") ? FormType.valueOf(n.get("formType").asString()) : FormType.MODEL4;
            r.province = Province.valueOf(n.path("province").asString());
            r.reason = r.formType == FormType.MODEL4 && n.hasNonNull("reason") ? Model4Reason.valueOf(n.get("reason").asString()) : null;
            r.status = n.hasNonNull("status") ? Model4Status.valueOf(n.get("status").asString()) : Model4Status.GENERATED;
            r.payloadJson = json.writeValueAsString(remapWeapons(n.path("details"), weaponIds));
            forms.save(r);
            nf++;
        }
        int nfiles = 0;
        for (JsonNode n : data.path("attachments")) {
            AttachmentKind kind = AttachmentKind.valueOf(n.path("kind").asString("DOCUMENT"));
            Long weaponId = n.hasNonNull("weaponId") ? weaponIds.get(n.get("weaponId").asLong()) : null;
            Long licenceId = n.hasNonNull("licenceId") ? licenceIds.get(n.get("licenceId").asLong()) : null;
            if (weaponId == null && licenceId == null) {
                continue; // listing photos stay on the old installation
            }
            Attachment a = new Attachment();
            a.ownerId = userId;
            a.weaponId = weaponId;
            a.licenceId = licenceId;
            a.kind = kind;
            a.title = text(n, "title");
            a.sortOrder = n.path("sortOrder").asInt(0);
            if (kind == AttachmentKind.LINK) {
                a.url = text(n, "url");
            } else {
                byte[] content = files.get(n.path("id").asLong());
                String type = Uploads.sniff(content);
                if (type == null) {
                    continue;
                }
                a.content = content;
                a.contentType = type;
                a.fileName = Uploads.safeFileName(text(n, "fileName"));
                a.sizeBytes = (long) content.length;
            }
            attachments.save(a);
            nfiles++;
        }
        return new ImportResult(nw, nl, nh, na, nc, nr, ns, nf, nfiles);
    }

    private JsonNode remapWeapons(JsonNode payload, Map<Long, Long> weaponIds) {
        String s = payload.toString();
        JsonNode copy = json.readTree(s);
        for (String list : new String[]{"weapons", "add", "remove"}) {
            for (JsonNode w : copy.path(list)) {
                if (w instanceof tools.jackson.databind.node.ObjectNode o && o.hasNonNull("weaponId")) {
                    Long mapped = weaponIds.get(o.get("weaponId").asLong());
                    if (mapped == null) {
                        o.putNull("weaponId");
                    } else {
                        o.put("weaponId", mapped);
                    }
                }
            }
        }
        if (copy instanceof tools.jackson.databind.node.ObjectNode o && o.has("cohabitantIds")) {
            o.putArray("cohabitantIds"); // household ids changed; select them again when reusing
        }
        return copy;
    }

    /** Fills only empty profile fields, never e-mail, password or role. */
    private void importProfile(User me, JsonNode p, JsonNode signature) {
        if (me.birthDate == null) me.birthDate = date(p, "birthDate");
        if (blank(me.birthPlace)) me.birthPlace = text(p, "birthPlace");
        if (blank(me.nationalNumber)) me.nationalNumber = text(p, "nationalNumber");
        if (blank(me.nationality)) me.nationality = text(p, "nationality");
        if (blank(me.profession)) me.profession = text(p, "profession");
        if (blank(me.phone)) me.phone = text(p, "phone");
        if (blank(me.mobile)) me.mobile = text(p, "mobile");
        if (blank(me.street)) {
            me.street = text(p, "street");
            me.houseNumber = text(p, "houseNumber");
            me.box = text(p, "box");
            me.postalCode = text(p, "postalCode");
            me.city = text(p, "city");
            me.country = text(p, "country");
        }
        if (me.province == null && p.hasNonNull("province")) me.province = Province.valueOf(p.get("province").asString());
        if (me.signature == null && signature != null && signature.isString()) me.signature = Base64.getDecoder().decode(signature.asString());
        users.save(me);
    }

    private static boolean blank(String s) {
        return s == null || s.isBlank();
    }

    private static String text(JsonNode n, String field) {
        return n.hasNonNull(field) ? n.get(field).asString() : null;
    }

    private static LocalDate date(JsonNode n, String field) {
        return n.hasNonNull(field) ? LocalDate.parse(n.get(field).asString()) : null;
    }
}
