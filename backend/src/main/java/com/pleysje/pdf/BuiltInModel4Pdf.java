package com.pleysje.pdf;

import com.pleysje.domain.Enums.Model4Reason;
import java.awt.Color;
import java.io.IOException;
import java.util.List;
import java.util.Map;

/** Generates a clean, complete Model 4 request from scratch (used when no official template is configured). */
public final class BuiltInModel4Pdf extends PdfLayout {

    public byte[] render(Map<String, String> d, Model4Payload p, String lang, String authorityAddress, byte[] signature)
            throws IOException {
        return build("Model 4 - " + d.get("applicant.fullName"), lang, () -> {
            header(L("title"), L("law"));
            addressee(d.get("authority"), authorityAddress);

            section(L("s.applicant"));
            row(new String[]{L("lastName"), L("firstName")}, new String[]{d.get("applicant.lastName"), d.get("applicant.firstName")});
            row(new String[]{L("birth"), L("nn")}, new String[]{d.get("applicant.birthPlaceAndDate"), d.get("applicant.nationalNumber")});
            row(new String[]{L("nationality"), L("profession")}, new String[]{d.get("applicant.nationality"), d.get("applicant.profession")});
            row(new String[]{L("address")}, new String[]{join(d.get("applicant.address"), d.get("applicant.country"))});
            row(new String[]{L("phone"), L("mobile"), L("email")},
                    new String[]{d.get("applicant.phone"), d.get("applicant.mobile"), d.get("applicant.email")});

            section(L("s.weapons"));
            weaponTable(p.weapons());
            text(regular, 8.5f, MARGIN, y - 2, L("count") + ": " + p.weapons().size(), LABEL);
            y -= 16;

            section(L("s.reason"));
            for (Model4Reason r : Model4Reason.values()) {
                ensure(14);
                checkbox(MARGIN, y - 9, r == p.reason());
                text(r == p.reason() ? bold : regular, 9, MARGIN + 16, y - 8, Labels.reason(lang, r), Color.BLACK);
                y -= 13;
            }
            if (!d.get("reason.details").isBlank()) {
                y -= 2;
                row(new String[]{L("details")}, new String[]{d.get("reason.details")});
            }

            section(L("s.origin"));
            row(new String[]{L("seller.type"), L("seller.approval")}, new String[]{d.get("seller.typeLabel"), d.get("seller.approvalNumber")});
            row(new String[]{L("seller.name"), L("seller.address")}, new String[]{d.get("seller.name"), d.get("seller.address")});

            section(L("s.licences"));
            String ssl = d.get("sportLicence.number");
            if (!d.get("sportLicence.expiry").isBlank()) {
                ssl = ssl + " (" + L("validUntil") + " " + d.get("sportLicence.expiry") + ")";
            }
            row(new String[]{L("ssl"), L("hunting")}, new String[]{ssl, d.get("huntingPermit.number")});
            row(new String[]{L("club")}, new String[]{d.get("club.name")});

            List<String> att = p.attachments() == null ? List.of() : p.attachments();
            section(L("s.attachments"));
            for (String a : Model4Payload.ATTACHMENTS) {
                ensure(14);
                checkbox(MARGIN, y - 9, att.contains(a));
                text(regular, 9, MARGIN + 16, y - 8, L("att." + a), Color.BLACK);
                y -= 13;
            }
            if (!d.get("remarks").isBlank()) {
                y -= 4;
                row(new String[]{L("s.remarks")}, new String[]{d.get("remarks")});
            }

            ensure(130);
            section(L("s.declaration"));
            y = paragraph(regular, 9.5f, L("declaration"), MARGIN, y - 2, WIDTH, Color.BLACK, 12) - 6;
            row(new String[]{L("place"), L("date")}, new String[]{d.get("sign.place"), d.get("sign.date")});
            ensure(70);
            signatureBox(MARGIN, WIDTH / 2, L("signature"), signature);
            y -= 70;
        });
    }
}
