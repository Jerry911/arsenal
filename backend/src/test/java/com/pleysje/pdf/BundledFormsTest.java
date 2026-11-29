package com.pleysje.pdf;

import static org.assertj.core.api.Assertions.assertThat;

import com.pleysje.domain.Enums.FormType;
import com.pleysje.domain.HouseholdMember;
import com.pleysje.domain.Province;
import com.pleysje.domain.ProvinceTemplate;
import com.pleysje.domain.Weapon;
import com.pleysje.service.BundledForms;
import com.pleysje.service.BundledForms.Bundled;
import com.pleysje.service.FormService;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.interactive.form.PDField;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;
import tools.jackson.databind.json.JsonMapper;

/**
 * Checks every official form that ships with Arsenal: it loads, the mapping only names fields that exist and data keys
 * that exist, and filling it with the sample applicant puts the data where the mapping says.
 * <p>
 * Run with {@code -Dforms.preview=/some/dir} to also write the filled PDFs and PNG pages there for a visual check.
 */
class BundledFormsTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final BundledForms BUNDLED = new BundledForms(null, JSON);
    private static final FormService FORMS = new FormService(null, null, null, null, null, JSON);

    @Test
    void theFlemishProvincesShipWithTheirOfficialModel4() throws Exception {
        long jsonFiles;
        try (Stream<Path> files = Files.list(Path.of("src/main/resources/forms/model4"))) {
            jsonFiles = files.filter(f -> f.toString().endsWith(".json")).count();
        }
        assertThat(BUNDLED.all()).hasSize((int) jsonFiles);
        for (Province p : List.of(Province.ANTWERPEN, Province.LIMBURG, Province.OOST_VLAANDEREN,
                Province.VLAAMS_BRABANT, Province.WEST_VLAANDEREN)) {
            assertThat(BUNDLED.find(p, FormType.MODEL4)).as(p.name()).isPresent();
        }
    }

    @TestFactory
    Stream<DynamicTest> everyBundledForm() {
        return BUNDLED.all().stream().map(b -> DynamicTest.dynamicTest(b.definition().province().name(), () -> check(b)));
    }

    private void check(Bundled b) throws Exception {
        Map<String, String> mapping = b.definition().mapping();
        Set<String> fieldNames = new HashSet<>();
        for (var f : TemplateFiller.fields(b.pdf())) {
            fieldNames.add(f.name());
        }
        // 1. every mapped field exists in the PDF, and every field is mentioned (possibly with "" = left empty)
        assertThat(fieldNames).as("fields in the PDF").isNotEmpty();
        assertThat(mapping.keySet()).as("mapped fields that do not exist").isSubsetOf(fieldNames);
        assertThat(fieldNames).as("fields missing from the mapping (map them to \"\" to leave them empty)")
                .isSubsetOf(mapping.keySet());

        // 2. every data key used exists
        Set<String> known = knownKeys();
        List<String> unknown = new ArrayList<>();
        for (String expr : mapping.values()) {
            for (String key : keysIn(expr)) {
                if (!known.contains(key) && !key.equals(Model4Data.SIGNATURE_IMAGE)) {
                    unknown.add(key + "  (in: " + expr + ")");
                }
            }
        }
        assertThat(unknown).as("unknown data keys").isEmpty();

        // 3. filling puts the applicant's data in the fields mapped to it
        ProvinceTemplate t = template(b);
        Province p = b.definition().province();
        byte[] one = FORMS.fillModel4Template(t, SampleData.user(), SampleData.model4(p).withWeapons(
                SampleData.model4(p).weapons().subList(0, 1)), "nl", TestForms.png(), SampleData.inventory(), SampleData.cohabitants());
        try (PDDocument doc = Loader.loadPDF(one)) {
            var form = doc.getDocumentCatalog().getAcroForm();
            for (Map.Entry<String, String> e : mapping.entrySet()) {
                PDField f = form.getField(e.getKey());
                if (f == null) {
                    continue;
                }
                if (e.getValue().equals("applicant.lastName")) {
                    assertThat(f.getValueAsString()).as(e.getKey()).isEqualTo("Kuypers");
                }
                if (e.getValue().equals("weapon1.serialNumber")) {
                    assertThat(f.getValueAsString()).as(e.getKey()).isEqualTo("ABC123");
                }
            }
        }

        // 4. two weapons: the weapon pages are repeated when the form holds fewer
        byte[] two = FORMS.fillModel4Template(t, SampleData.user(), SampleData.model4(p), "nl", TestForms.png(),
                SampleData.inventory(), SampleData.cohabitants());
        int pagesOne;
        int pagesTwo;
        String text;
        try (PDDocument d1 = Loader.loadPDF(one); PDDocument d2 = Loader.loadPDF(two)) {
            pagesOne = d1.getNumberOfPages();
            pagesTwo = d2.getNumberOfPages();
            text = new PDFTextStripper().getText(d2);
        }
        Integer perForm = t.weaponsPerForm;
        if (perForm != null && perForm < 2) {
            int repeated = TemplateFiller.pages(t.weaponPages).isEmpty() ? pagesOne : TemplateFiller.pages(t.weaponPages).size();
            assertThat(pagesTwo).as("pages with two weapons").isEqualTo(pagesOne + repeated);
            assertThat(text).as("second weapon on the repeated page").contains("T3X998877");
        } else {
            assertThat(pagesTwo).isEqualTo(pagesOne);
        }

        String dir = System.getProperty("forms.preview");
        if (dir != null && !dir.isBlank()) {
            preview(new File(dir), p.name().toLowerCase(), one, two);
        }
    }

    /** The data keys an expression refers to (literals and the contents of [lookups] are skipped). */
    static List<String> keysIn(String expr) {
        List<String> keys = new ArrayList<>();
        for (String alt : expr.replaceAll("\\[[^]]*]", "").split("\\|")) {
            for (String part : alt.split("\\?|&")) {
                String t = part.trim();
                if (t.isEmpty() || t.startsWith("=")) {
                    break; // a literal runs to the end of the alternative
                }
                keys.add(t.startsWith("!") ? t.substring(1).trim() : t);
            }
        }
        return keys;
    }

    static ProvinceTemplate template(Bundled b) {
        ProvinceTemplate t = new ProvinceTemplate();
        t.province = b.definition().province();
        t.formType = b.definition().formType();
        new BundledForms(null, JSON).apply(t, b);
        return t;
    }

    /** All data keys a Model 4 fill can produce (six weapons, inventory and household included). */
    static Set<String> knownKeys() {
        var p = SampleData.model4(Province.ANTWERPEN);
        List<Model4Payload.WeaponItem> six = new ArrayList<>();
        for (int i = 0; i < Model4Data.MAX_WEAPONS; i++) {
            six.add(p.weapons().get(i % 2));
        }
        Map<String, String> data = Model4Data.build(SampleData.user(), p.withWeapons(six), "nl");
        List<Weapon> inv = new ArrayList<>();
        for (int i = 0; i < Model4Data.MAX_INVENTORY; i++) {
            inv.add(SampleData.inventory().get(i % 2));
        }
        Model4Data.inventory(data, inv, "nl");
        List<HouseholdMember> hh = new ArrayList<>();
        for (int i = 0; i < Model4Data.MAX_COHABITANTS; i++) {
            hh.add(SampleData.cohabitants().getFirst());
        }
        Model4Data.cohabitants(data, hh);
        return data.keySet();
    }

    private static void preview(File dir, String name, byte[] one, byte[] two) throws Exception {
        dir.mkdirs();
        Files.write(new File(dir, name + "-1-weapon.pdf").toPath(), one);
        Files.write(new File(dir, name + "-2-weapons.pdf").toPath(), two);
        try (PDDocument doc = Loader.loadPDF(two)) {
            PDFRenderer r = new PDFRenderer(doc);
            for (int i = 0; i < doc.getNumberOfPages(); i++) {
                javax.imageio.ImageIO.write(r.renderImageWithDPI(i, 90), "png", new File(dir, name + "-p" + (i + 1) + ".png"));
            }
        }
    }
}
