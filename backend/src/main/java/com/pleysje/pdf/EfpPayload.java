package com.pleysje.pdf;

import com.pleysje.domain.Province;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;

/** Application for (or change to) a European firearms pass. */
public record EfpPayload(
        @NotNull Province province,
        String language,
        /** NEW, MODIFY or RENEWAL */
        @NotNull String requestType,
        @Size(max = 100) String passNumber,
        LocalDate passExpiry,
        @Size(max = 10) @Valid List<Model4Payload.WeaponItem> add,
        @Size(max = 10) @Valid List<Model4Payload.WeaponItem> remove,
        @Size(max = 100) String place,
        LocalDate date,
        List<String> attachments,
        @Size(max = 2000) String remarks,
        boolean signApplicant) {

    public static final List<String> ATTACHMENTS = List.of("PHOTO", "ID_COPY", "LICENCE_COPIES", "SSL_COPY", "HUNTING_COPY", "OLD_PASS");

    public List<Model4Payload.WeaponItem> addList() {
        return add == null ? List.of() : add;
    }

    public List<Model4Payload.WeaponItem> removeList() {
        return remove == null ? List.of() : remove;
    }
}
