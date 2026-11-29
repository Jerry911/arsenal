package com.pleysje.web;

import com.pleysje.security.CurrentUser;
import com.pleysje.service.RangeService;
import com.pleysje.service.RangeService.MailResult;
import com.pleysje.service.RangeService.Member;
import com.pleysje.service.RangeService.MyStatus;
import com.pleysje.service.RangeService.Visit;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/range")
public class RangeController {

    private final RangeService range;
    private final CurrentUser current;

    public RangeController(RangeService range, CurrentUser current) {
        this.range = range;
        this.current = current;
    }

    // ---- members: own check-in ----

    @GetMapping("/me")
    public MyStatus me() {
        return range.myStatus(current.id());
    }

    @PostMapping("/check-in")
    public Visit checkIn(@RequestBody(required = false) Map<String, String> body) {
        return range.checkIn(current.id(), null, body == null ? null : body.get("lane"));
    }

    @PostMapping("/check-out")
    public Visit checkOut() {
        return range.checkOutUser(current.id());
    }

    // ---- staff ----

    @GetMapping("/staff/members")
    public List<Member> members(@RequestParam(required = false) String q) {
        return range.members(q);
    }

    @GetMapping("/staff/present")
    public List<Visit> present() {
        return range.present();
    }

    @GetMapping("/staff/visits")
    public List<Visit> visits(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                              @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return range.history(from, to);
    }

    @GetMapping("/staff/register.csv")
    public ResponseEntity<byte[]> register(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                           @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return ResponseEntity.ok()
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"schietregister-" + from + "-" + to + ".csv\"")
                .body(range.registerCsv(from, to).getBytes(StandardCharsets.UTF_8));
    }

    @PostMapping("/staff/members/{userId}/check-in")
    public Visit staffCheckIn(@PathVariable Long userId, @RequestBody(required = false) Map<String, String> body) {
        return range.checkIn(userId, current.id(), body == null ? null : body.get("lane"));
    }

    @PostMapping("/staff/members/{userId}/check-out")
    public Visit staffCheckOutMember(@PathVariable Long userId) {
        return range.checkOutUser(userId);
    }

    @PostMapping("/staff/visits/{visitId}/check-out")
    public Visit staffCheckOut(@PathVariable Long visitId) {
        range.signVisit(visitId, current.id());
        return range.checkOutVisit(visitId);
    }

    /** Sign the visit in the member's shooting log (for self check-ins). */
    @PostMapping("/staff/visits/{visitId}/sign")
    public Map<String, Boolean> sign(@PathVariable Long visitId) {
        range.signVisit(visitId, current.id());
        return Map.of("signed", true);
    }

    public record MailRequest(String audience, String subject, String body) {
    }

    @PostMapping("/staff/email")
    public MailResult email(@RequestBody MailRequest req) {
        return range.email(req.audience(), req.subject(), req.body());
    }
}
