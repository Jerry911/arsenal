package com.pleysje.service;

import com.pleysje.domain.Attachment;
import com.pleysje.domain.Enums.AttachmentKind;
import com.pleysje.domain.Enums.ListingStatus;
import com.pleysje.domain.Listing;
import com.pleysje.repo.AttachmentRepository;
import com.pleysje.repo.AttachmentRepository.Meta;
import com.pleysje.repo.LicenceRepository;
import com.pleysje.repo.ListingRepository;
import com.pleysje.repo.WeaponRepository;
import com.pleysje.web.ApiException;
import java.io.IOException;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

/** Photos, documents and links of weapons, licences and noticeboard listings. */
@Service
public class AttachmentService {

    public static final int MAX_PHOTOS_PER_WEAPON = 12;
    public static final int MAX_PHOTOS_PER_LISTING = 8;

    private final AttachmentRepository repo;
    private final WeaponRepository weapons;
    private final LicenceRepository licences;
    private final ListingRepository listings;
    private final SettingsService settings;

    public AttachmentService(AttachmentRepository repo, WeaponRepository weapons, LicenceRepository licences,
                             ListingRepository listings, SettingsService settings) {
        this.repo = repo;
        this.weapons = weapons;
        this.licences = licences;
        this.listings = listings;
        this.settings = settings;
    }

    public enum Target { WEAPON, LICENCE, LISTING }

    @Transactional(readOnly = true)
    public List<Meta> list(Long userId, Target target, Long targetId) {
        checkTarget(userId, target, targetId);
        return switch (target) {
            case WEAPON -> repo.forWeapon(userId, targetId);
            case LICENCE -> repo.forLicence(userId, targetId);
            case LISTING -> repo.forListing(targetId);
        };
    }

    @Transactional
    public Meta upload(Long userId, Target target, Long targetId, AttachmentKind kind, String title, MultipartFile file)
            throws IOException {
        checkTarget(userId, target, targetId);
        if (file == null || file.isEmpty()) {
            throw ApiException.bad("file_missing", "No file");
        }
        if (file.getSize() > Uploads.MAX_FILE) {
            throw ApiException.bad("file_too_large", "Files can be at most 15 MB");
        }
        byte[] bytes = file.getBytes();
        String type = Uploads.sniff(bytes);
        if (type == null) {
            throw ApiException.bad("file_type", "Only JPEG, PNG, WebP, GIF and PDF files are allowed");
        }
        AttachmentKind k = target == Target.LISTING ? AttachmentKind.PHOTO : (kind == null ? AttachmentKind.DOCUMENT : kind);
        if (k == AttachmentKind.PHOTO && !Uploads.isImage(type)) {
            throw ApiException.bad("file_type", "A photo must be an image");
        }
        if (k == AttachmentKind.LINK) {
            throw ApiException.bad("file_type", "Use a link, not a file");
        }
        if (target == Target.WEAPON && k == AttachmentKind.PHOTO && repo.countPhotosOfWeapon(targetId) >= MAX_PHOTOS_PER_WEAPON) {
            throw ApiException.bad("too_many_photos", "At most 12 photos per weapon");
        }
        if (target == Target.LISTING && repo.countOfListing(targetId) >= MAX_PHOTOS_PER_LISTING) {
            throw ApiException.bad("too_many_photos", "At most 8 photos per listing");
        }
        Attachment a = base(userId, target, targetId, k, title);
        a.fileName = Uploads.safeFileName(file.getOriginalFilename());
        a.contentType = type;
        a.sizeBytes = (long) bytes.length;
        a.content = bytes;
        return meta(repo.save(a));
    }

    @Transactional
    public Meta link(Long userId, Target target, Long targetId, String title, String url) {
        checkTarget(userId, target, targetId);
        if (target == Target.LISTING) {
            throw ApiException.bad("link_not_allowed", "Listings only have photos");
        }
        if (url == null || !url.matches("^https?://[^\\s]{3,990}$")) {
            throw ApiException.bad("url_invalid", "Links must start with http:// or https://");
        }
        Attachment a = base(userId, target, targetId, AttachmentKind.LINK, title);
        a.url = url.trim();
        return meta(repo.save(a));
    }

    @Transactional
    public void delete(Long userId, Long id) {
        Attachment a = repo.findById(id).filter(x -> x.ownerId.equals(userId)).orElseThrow(ApiException::notFound);
        repo.delete(a);
    }

    /** Content of an attachment: owners always, other users only for photos of visible noticeboard listings. */
    @Transactional(readOnly = true)
    public Attachment content(Long userId, Long id) {
        Attachment a = repo.findById(id).orElseThrow(ApiException::notFound);
        if (a.kind == AttachmentKind.LINK) {
            throw ApiException.notFound();
        }
        if (!a.ownerId.equals(userId)) {
            Listing l = a.listingId == null ? null : listings.findById(a.listingId).orElse(null);
            boolean visible = l != null && settings.get().noticeboardEnabled
                    && (l.status == ListingStatus.ACTIVE || l.status == ListingStatus.RESERVED);
            if (!visible) {
                throw ApiException.notFound();
            }
        }
        return a;
    }

    private Attachment base(Long userId, Target target, Long targetId, AttachmentKind kind, String title) {
        Attachment a = new Attachment();
        a.ownerId = userId;
        a.kind = kind;
        a.title = title == null || title.isBlank() ? null : title.trim();
        switch (target) {
            case WEAPON -> a.weaponId = targetId;
            case LICENCE -> a.licenceId = targetId;
            case LISTING -> a.listingId = targetId;
        }
        return a;
    }

    private void checkTarget(Long userId, Target target, Long targetId) {
        boolean ok = switch (target) {
            case WEAPON -> weapons.findByIdAndOwnerId(targetId, userId).isPresent();
            case LICENCE -> licences.findByIdAndOwnerId(targetId, userId).isPresent();
            case LISTING -> listings.findById(targetId).isPresent();
        };
        if (!ok) {
            throw ApiException.notFound();
        }
        if (target == Target.LISTING && !settings.get().noticeboardEnabled) {
            throw new ApiException(HttpStatus.FORBIDDEN, "noticeboard_off");
        }
    }

    static Meta meta(Attachment a) {
        return new Meta(a.id, a.ownerId, a.weaponId, a.licenceId, a.listingId, a.kind, a.title, a.fileName, a.contentType,
                a.sizeBytes, a.url, a.sortOrder, a.createdAt);
    }
}
