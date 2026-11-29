package com.pleysje.pdf;

import java.awt.Color;
import java.io.IOException;
import java.util.List;
import java.util.Map;

/** Application for a European firearms pass (new, modification or renewal). */
public final class EfpPdf extends PdfLayout {

    public byte[] render(Map<String, String> d, EfpPayload p, String lang, String authorityAddress, byte[] signature)
            throws IOException {
        return build("European firearms pass - " + d.get("applicant.fullName"), lang, () -> {
            header(L("efp.title"), L("efp.law"));
            addressee(d.get("authority"), authorityAddress);

            section(L("s.applicant"));
            row(new String[]{L("lastName"), L("firstName")}, new String[]{d.get("applicant.lastName"), d.get("applicant.firstName")});
            row(new String[]{L("birth"), L("nn")}, new String[]{d.get("applicant.birthPlaceAndDate"), d.get("applicant.nationalNumber")});
            row(new String[]{L("address")}, new String[]{d.get("applicant.address")});
            row(new String[]{L("phone"), L("mobile"), L("email")},
                    new String[]{d.get("applicant.phone"), d.get("applicant.mobile"), d.get("applicant.email")});

            section(L("efp.request"));
            for (String t : List.of("NEW", "MODIFY", "RENEWAL")) {
                ensure(14);
                checkbox(MARGIN, y - 9, t.equals(p.requestType()));
                text(t.equals(p.requestType()) ? bold : regular, 9, MARGIN + 16, y - 8, L("efp.type." + t), Color.BLACK);
                y -= 13;
            }
            y -= 4;
            row(new String[]{L("efp.passNumber"), L("efp.passExpiry")}, new String[]{d.get("efp.passNumber"), d.get("efp.passExpiry")});

            section(L("efp.add"));
            if (p.addList().isEmpty()) {
                text(regular, 9, MARGIN, y - 4, L("none"), LABEL);
                y -= 16;
            } else {
                weaponTable(p.addList());
            }
            section(L("efp.remove"));
            if (p.removeList().isEmpty()) {
                text(regular, 9, MARGIN, y - 4, L("none"), LABEL);
                y -= 16;
            } else {
                weaponTable(p.removeList());
            }

            List<String> att = p.attachments() == null ? List.of() : p.attachments();
            section(L("efp.attachments"));
            for (String a : EfpPayload.ATTACHMENTS) {
                ensure(14);
                checkbox(MARGIN, y - 9, att.contains(a));
                text(regular, 9, MARGIN + 16, y - 8, L("efp.att." + a), Color.BLACK);
                y -= 13;
            }
            if (p.remarks() != null && !p.remarks().isBlank()) {
                y -= 4;
                row(new String[]{L("s.remarks")}, new String[]{p.remarks()});
            }

            ensure(130);
            section(L("efp.declaration"));
            y = paragraph(regular, 9.5f, L("declaration"), MARGIN, y - 2, WIDTH, Color.BLACK, 12) - 6;
            row(new String[]{L("place"), L("date")}, new String[]{d.get("sign.place"), d.get("sign.date")});
            ensure(70);
            signatureBox(MARGIN, WIDTH / 2, L("signature"), signature);
            y -= 70;
        });
    }
}
