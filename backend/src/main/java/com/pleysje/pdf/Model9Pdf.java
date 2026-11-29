package com.pleysje.pdf;

import java.io.IOException;
import java.util.List;
import java.util.Map;

/** Model 9 in three copies (governor, acquirer, transferor) for every weapon. */
public final class Model9Pdf extends PdfLayout {

    private static final List<String> COPIES = List.of("GOVERNOR", "ACQUIRER", "TRANSFEROR");

    @Override
    protected String footer() {
        return L("m9.footer");
    }

    /** One data map per weapon; signatures may be null. */
    public byte[] render(List<Map<String, String>> perWeapon, String lang, byte[] transferorSignature, byte[] acquirerSignature)
            throws IOException {
        return build("Model 9", lang, () -> {
            boolean first = true;
            for (Map<String, String> d : perWeapon) {
                for (String copy : COPIES) {
                    if (!first) {
                        newPage();
                    }
                    first = false;
                    String label = L("m9.copy." + copy);
                    text(bold, 9, MARGIN + WIDTH - width(bold, 9, label), y, label, ACCENT);
                    header(L("m9.title"), L("m9.law"));

                    section(L("m9.transferor"));
                    row(new String[]{L("m9.fullName"), L("nn")}, new String[]{d.get("transferor.fullName"), d.get("transferor.nationalNumber")});
                    row(new String[]{L("birth"), L("address")}, new String[]{d.get("transferor.birthPlaceAndDate"), d.get("transferor.address")});

                    section(L("m9.acquirer"));
                    row(new String[]{L("m9.fullName"), L("nn")}, new String[]{d.get("acquirer.fullName"), d.get("acquirer.nationalNumber")});
                    row(new String[]{L("birth"), L("address")}, new String[]{d.get("acquirer.birthPlaceAndDate"), d.get("acquirer.address")});
                    String validity = d.get("acquirerLicence.expiry").isBlank() ? "" : " (" + L("validUntil") + " " + d.get("acquirerLicence.expiry") + ")";
                    row(new String[]{L("m9.licenceType"), L("m9.licenceNumber"), L("m9.categories")},
                            new String[]{d.get("acquirerLicence.type"), d.get("acquirerLicence.number") + validity, d.get("acquirerLicence.categories")});

                    section(L("m9.weapon"));
                    row(new String[]{L("type"), L("makeModel")}, new String[]{d.get("weapon.type"), d.get("weapon.makeModel")});
                    row(new String[]{L("calibre"), L("serial"), L("capacity"), L("barrel")},
                            new String[]{d.get("weapon.calibre"), d.get("weapon.serialNumber"), d.get("weapon.capacity"), d.get("weapon.barrelLength")});

                    section(L("m9.transfer"));
                    row(new String[]{L("place"), L("m9.transferDate")}, new String[]{d.get("transfer.place"), d.get("transfer.date")});
                    ensure(72);
                    float half = (WIDTH - 16) / 2;
                    signatureBox(MARGIN, half, L("m9.signTransferor"), transferorSignature);
                    signatureBox(MARGIN + half + 16, half, L("m9.signAcquirer"), acquirerSignature);
                    y -= 70;
                }
            }
        });
    }
}
