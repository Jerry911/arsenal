package com.pleysje.pdf;

import java.awt.Color;
import java.io.IOException;
import java.util.List;

/**
 * Declarations of the adult cohabitants that go with a Model 4 (art. 11, §3, 8° Wapenwet):
 * one page per cohabitant, with their signature if it was recorded in Arsenal.
 */
public final class CohabitantPdf extends PdfLayout {

    public record Person(String fullName, String birthPlace, String birthDate, String nationalNumber, byte[] signature) {
    }

    public byte[] render(String lang, String applicantName, String address, int weaponCount, String weaponsText,
                         String place, String date, List<Person> people) throws IOException {
        return build("Cohabitants - " + applicantName, lang, () -> {
            boolean first = true;
            for (Person c : people) {
                if (!first) {
                    newPage();
                }
                first = false;
                header(L("coh.title"), L("coh.law"));
                section(L("coh.cohabitant"));
                row(new String[]{L("coh.name"), L("nn")}, new String[]{c.fullName(), nz(c.nationalNumber())});
                row(new String[]{L("birth"), L("address")}, new String[]{
                        String.join(", ", List.of(nz(c.birthPlace()), nz(c.birthDate()))).replaceAll("^, |, $", ""), address});
                section(L("coh.declaration"));
                String text = L("coh.text").replace("{name}", c.fullName()).replace("{applicant}", applicantName)
                        .replace("{n}", String.valueOf(weaponCount)).replace("{weapons}", weaponsText);
                y = paragraph(regular, 10, text, MARGIN, y - 4, WIDTH, Color.BLACK, 14) - 10;
                row(new String[]{L("place"), L("date")}, new String[]{place, date});
                ensure(70);
                signatureBox(MARGIN, WIDTH / 2, L("coh.signature"), c.signature());
                y -= 70;
            }
        });
    }
}
