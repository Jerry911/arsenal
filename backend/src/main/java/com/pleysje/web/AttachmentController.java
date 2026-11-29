package com.pleysje.web;

import com.pleysje.domain.Attachment;
import com.pleysje.domain.Enums.AttachmentKind;
import com.pleysje.repo.AttachmentRepository.Meta;
import com.pleysje.repo.ListingRepository;
import com.pleysje.security.CurrentUser;
import com.pleysje.service.AttachmentService;
import com.pleysje.service.AttachmentService.Target;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
public class AttachmentController {

    private final AttachmentService service;
    private final ListingRepository listings;
    private final CurrentUser current;

    public AttachmentController(AttachmentService service, ListingRepository listings, CurrentUser current) {
        this.service = service;
        this.listings = listings;
        this.current = current;
    }

    private static Target target(String plural) {
        return switch (plural) {
            case "weapons" -> Target.WEAPON;
            case "licences" -> Target.LICENCE;
            case "listings" -> Target.LISTING;
            default -> throw ApiException.notFound();
        };
    }

    @GetMapping("/api/{type:weapons|licences|listings}/{id}/attachments")
    public List<Meta> list(@PathVariable String type, @PathVariable Long id) {
        return service.list(current.id(), target(type), id);
    }

    @PostMapping(value = "/api/{type:weapons|licences|listings}/{id}/attachments", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Meta upload(@PathVariable String type, @PathVariable Long id, @RequestParam("file") MultipartFile file,
                       @RequestParam(required = false) AttachmentKind kind, @RequestParam(required = false) String title)
            throws IOException {
        Target t = target(type);
        if (t == Target.LISTING) {
            // only the owner of the listing may add photos
            ensureListingOwner(id);
        }
        return service.upload(current.id(), t, id, kind, title, file);
    }

    @PostMapping(value = "/api/{type:weapons|licences}/{id}/links", consumes = MediaType.APPLICATION_JSON_VALUE)
    public Meta link(@PathVariable String type, @PathVariable Long id, @RequestBody Map<String, String> body) {
        return service.link(current.id(), target(type), id, body.get("title"), body.get("url"));
    }

    @DeleteMapping("/api/attachments/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        service.delete(current.id(), id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/api/attachments/{id}")
    public ResponseEntity<byte[]> content(@PathVariable Long id, @RequestParam(defaultValue = "false") boolean download) {
        Attachment a = service.content(current.id(), id);
        ContentDisposition cd = (download ? ContentDisposition.attachment() : ContentDisposition.inline())
                .filename(a.fileName == null ? "file" : a.fileName, java.nio.charset.StandardCharsets.UTF_8).build();
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(a.contentType))
                .header(HttpHeaders.CONTENT_DISPOSITION, cd.toString())
                .header("X-Content-Type-Options", "nosniff")
                .cacheControl(CacheControl.noStore())
                .body(a.content);
    }

    private void ensureListingOwner(Long listingId) {
        listings.findByIdAndOwnerId(listingId, current.id()).orElseThrow(ApiException::notFound);
    }
}
