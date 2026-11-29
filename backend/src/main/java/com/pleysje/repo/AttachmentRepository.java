package com.pleysje.repo;

import com.pleysje.domain.Attachment;
import com.pleysje.domain.Enums.AttachmentKind;
import java.time.Instant;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface AttachmentRepository extends JpaRepository<Attachment, Long> {

    /** Metadata only, without loading (and decrypting) the content. */
    record Meta(Long id, Long ownerId, Long weaponId, Long licenceId, Long listingId, AttachmentKind kind, String title,
                String fileName, String contentType, Long sizeBytes, String url, int sortOrder, Instant createdAt) {
    }

    String META = "select new com.pleysje.repo.AttachmentRepository$Meta(a.id, a.ownerId, a.weaponId, a.licenceId,"
            + " a.listingId, a.kind, a.title, a.fileName, a.contentType, a.sizeBytes, a.url, a.sortOrder, a.createdAt)"
            + " from Attachment a ";

    @Query(META + "where a.ownerId = ?1 and a.weaponId = ?2 order by a.kind, a.sortOrder, a.id")
    List<Meta> forWeapon(Long ownerId, Long weaponId);

    @Query(META + "where a.ownerId = ?1 and a.licenceId = ?2 order by a.kind, a.sortOrder, a.id")
    List<Meta> forLicence(Long ownerId, Long licenceId);

    @Query(META + "where a.listingId = ?1 order by a.sortOrder, a.id")
    List<Meta> forListing(Long listingId);

    @Query(META + "where a.ownerId = ?1 order by a.id")
    List<Meta> forOwner(Long ownerId);

    @Query("select count(a) from Attachment a where a.weaponId = ?1 and a.kind = com.pleysje.domain.Enums.AttachmentKind.PHOTO")
    long countPhotosOfWeapon(Long weaponId);

    @Query("select count(a) from Attachment a where a.listingId = ?1")
    long countOfListing(Long listingId);

    @Query("select a.weaponId, min(a.id) from Attachment a where a.ownerId = ?1 and a.kind = com.pleysje.domain.Enums.AttachmentKind.PHOTO"
            + " and a.weaponId is not null group by a.weaponId")
    List<Object[]> firstPhotoPerWeapon(Long ownerId);

    @Query("select a.listingId, min(a.id) from Attachment a where a.listingId in ?1 group by a.listingId")
    List<Object[]> firstPhotoPerListing(List<Long> listingIds);

    void deleteByOwnerId(Long ownerId);
}
