package com.pleysje.web;

import com.pleysje.domain.HouseholdMember;
import com.pleysje.domain.User;
import com.pleysje.repo.HouseholdMemberRepository;
import com.pleysje.repo.UserRepository;
import com.pleysje.security.CurrentUser;
import com.pleysje.service.UserService;
import com.pleysje.service.Uploads;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/** Family members / cohabitants and signatures (own signature and theirs). */
@RestController
public class HouseholdController {

    private final HouseholdMemberRepository members;
    private final UserRepository users;
    private final CurrentUser current;

    public HouseholdController(HouseholdMemberRepository members, UserRepository users, CurrentUser current) {
        this.members = members;
        this.users = users;
        this.current = current;
    }

    public record MemberDto(Long id, @NotBlank @Size(max = 100) String firstName, @NotBlank @Size(max = 100) String lastName,
                            @Size(max = 50) String relationship, LocalDate birthDate, @Size(max = 150) String birthPlace,
                            @Size(max = 20) String nationalNumber, boolean hasSignature, boolean adult) {
        static MemberDto of(HouseholdMember m) {
            return new MemberDto(m.id, m.firstName, m.lastName, m.relationship, m.birthDate, m.birthPlace, m.nationalNumber,
                    m.signature != null, m.isAdult(LocalDate.now()));
        }
    }

    @GetMapping("/api/household")
    public List<MemberDto> list() {
        return members.findByOwnerIdOrderByLastNameAscFirstNameAsc(current.id()).stream().map(MemberDto::of).toList();
    }

    @PostMapping("/api/household")
    public MemberDto create(@Valid @RequestBody MemberDto dto) {
        HouseholdMember m = new HouseholdMember();
        m.ownerId = current.id();
        apply(m, dto);
        return MemberDto.of(members.save(m));
    }

    @PutMapping("/api/household/{id}")
    public MemberDto update(@PathVariable Long id, @Valid @RequestBody MemberDto dto) {
        HouseholdMember m = members.findByIdAndOwnerId(id, current.id()).orElseThrow(ApiException::notFound);
        apply(m, dto);
        return MemberDto.of(members.save(m));
    }

    @DeleteMapping("/api/household/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        members.delete(members.findByIdAndOwnerId(id, current.id()).orElseThrow(ApiException::notFound));
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/api/household/{id}/signature")
    public MemberDto signature(@PathVariable Long id, @RequestBody Map<String, String> body) {
        HouseholdMember m = members.findByIdAndOwnerId(id, current.id()).orElseThrow(ApiException::notFound);
        m.signature = body.get("dataUrl") == null ? null : Uploads.signaturePng(body.get("dataUrl"));
        return MemberDto.of(members.save(m));
    }

    @GetMapping("/api/household/{id}/signature")
    public ResponseEntity<byte[]> signatureImage(@PathVariable Long id) {
        HouseholdMember m = members.findByIdAndOwnerId(id, current.id()).orElseThrow(ApiException::notFound);
        return png(m.signature);
    }

    // ---- own signature ----

    @GetMapping("/api/me/signature")
    public ResponseEntity<byte[]> mySignature() {
        return png(current.user().signature);
    }

    @PutMapping("/api/me/signature")
    public Map<String, Boolean> setMySignature(@RequestBody Map<String, String> body) {
        User u = current.user();
        u.signature = body.get("dataUrl") == null ? null : Uploads.signaturePng(body.get("dataUrl"));
        users.save(u);
        return Map.of("hasSignature", u.signature != null);
    }

    private static ResponseEntity<byte[]> png(byte[] bytes) {
        if (bytes == null) {
            return ResponseEntity.noContent().build();
        }
        return ResponseEntity.ok().contentType(MediaType.IMAGE_PNG).cacheControl(CacheControl.noStore()).body(bytes);
    }

    private static void apply(HouseholdMember m, MemberDto d) {
        m.firstName = d.firstName().trim();
        m.lastName = d.lastName().trim();
        m.relationship = d.relationship();
        m.birthDate = d.birthDate();
        m.birthPlace = d.birthPlace();
        m.nationalNumber = UserService.normaliseNationalNumber(d.nationalNumber());
    }
}
