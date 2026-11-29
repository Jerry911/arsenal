package com.pleysje.pdf;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.multipdf.PDFMergerUtility;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;
import org.apache.pdfbox.pdmodel.interactive.annotation.PDAnnotationWidget;
import org.apache.pdfbox.pdmodel.interactive.form.PDAcroForm;
import org.apache.pdfbox.pdmodel.interactive.form.PDButton;
import org.apache.pdfbox.pdmodel.interactive.form.PDCheckBox;
import org.apache.pdfbox.pdmodel.interactive.form.PDChoice;
import org.apache.pdfbox.pdmodel.interactive.form.PDField;
import org.apache.pdfbox.pdmodel.interactive.form.PDRadioButton;
import org.apache.pdfbox.pdmodel.interactive.form.PDSignatureField;
import org.apache.pdfbox.pdmodel.interactive.form.PDTerminalField;
import org.apache.pdfbox.pdmodel.interactive.form.PDTextField;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Fills an official, fillable (AcroForm) province PDF. The mapping says which data key goes into
 * which PDF field; a mapping value starting with "=" is written literally.
 */
public final class TemplateFiller {

    private static final Logger log = LoggerFactory.getLogger(TemplateFiller.class);

    private TemplateFiller() {
    }

    public record FieldInfo(String name, String type, List<String> options, String suggestion) {
    }

    /** Lists the fillable fields of a PDF; throws if the PDF has none. */
    public static List<FieldInfo> fields(byte[] pdf) throws IOException {
        try (PDDocument doc = Loader.loadPDF(pdf)) {
            PDAcroForm form = doc.getDocumentCatalog().getAcroForm();
            List<FieldInfo> out = new ArrayList<>();
            if (form == null) {
                return out;
            }
            for (PDField f : form.getFieldTree()) {
                if (!(f instanceof PDTerminalField) || f instanceof PDSignatureField) {
                    continue;
                }
                String type;
                List<String> options = List.of();
                if (f instanceof PDCheckBox cb) {
                    type = "checkbox";
                    options = new ArrayList<>(cb.getOnValues());
                } else if (f instanceof PDRadioButton rb) {
                    type = "radio";
                    options = new ArrayList<>(rb.getOnValues());
                } else if (f instanceof PDChoice ch) {
                    type = "choice";
                    options = ch.getOptionsExportValues();
                } else if (f instanceof PDButton) {
                    continue; // push buttons
                } else {
                    type = "text";
                }
                out.add(new FieldInfo(f.getFullyQualifiedName(), type, options, suggest(f.getFullyQualifiedName(), type)));
            }
            return out;
        }
    }

    public static byte[] fill(byte[] pdf, Map<String, String> mapping, Map<String, String> data, boolean flatten)
            throws IOException {
        return fill(pdf, mapping, data, flatten, Map.of());
    }

    /**
     * Fills the form. {@code images} maps data keys (e.g. {@link Model4Data#SIGNATURE_IMAGE}) to PNG bytes; a field mapped
     * to such a key gets the image drawn on its position instead of text.
     */
    public static byte[] fill(byte[] pdf, Map<String, String> mapping, Map<String, String> data, boolean flatten,
                              Map<String, byte[]> images) throws IOException {
        try (PDDocument doc = Loader.loadPDF(pdf)) {
            PDAcroForm form = doc.getDocumentCatalog().getAcroForm();
            if (form == null) {
                throw new IOException("PDF has no form fields");
            }
            for (Map.Entry<String, String> e : mapping.entrySet()) {
                String source = e.getValue();
                if (source == null || source.isBlank()) {
                    continue;
                }
                PDField f = form.getField(e.getKey());
                if (f == null) {
                    continue;
                }
                if (images.containsKey(source) || Model4Data.SIGNATURE_IMAGE.equals(source)) {
                    byte[] png = images.get(source);
                    if (png != null && png.length > 0) {
                        drawImage(doc, f, png);
                    }
                    continue;
                }
                String value = source.startsWith("=") ? source.substring(1) : data.getOrDefault(source, "");
                try {
                    set(f, value);
                } catch (Exception ex) {
                    log.warn("Could not fill field '{}': {}", e.getKey(), ex.getMessage());
                }
            }
            if (flatten) {
                form.flatten();
            }
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            doc.save(out);
            return out.toByteArray();
        }
    }

    private static void drawImage(PDDocument doc, PDField f, byte[] png) throws IOException {
        PDImageXObject img = PDImageXObject.createFromByteArray(doc, png, "signature");
        for (PDAnnotationWidget w : f.getWidgets()) {
            PDPage page = w.getPage();
            if (page == null) {
                for (PDPage p : doc.getPages()) {
                    if (p.getAnnotations().contains(w)) {
                        page = p;
                        break;
                    }
                }
            }
            if (page == null) {
                continue;
            }
            PDRectangle r = w.getRectangle();
            float scale = Math.min(r.getWidth() / img.getWidth(), r.getHeight() / img.getHeight());
            float iw = img.getWidth() * scale;
            float ih = img.getHeight() * scale;
            try (PDPageContentStream cs = new PDPageContentStream(doc, page, PDPageContentStream.AppendMode.APPEND, true, true)) {
                cs.drawImage(img, r.getLowerLeftX() + (r.getWidth() - iw) / 2, r.getLowerLeftY() + (r.getHeight() - ih) / 2, iw, ih);
            }
        }
    }

    /** Concatenates PDFs (e.g. a Model 4 followed by the cohabitant declarations). */
    public static byte[] merge(List<byte[]> pdfs) throws IOException {
        if (pdfs.size() == 1) {
            return pdfs.getFirst();
        }
        try (PDDocument target = new PDDocument()) {
            PDFMergerUtility merger = new PDFMergerUtility();
            List<PDDocument> open = new ArrayList<>();
            try {
                for (byte[] b : pdfs) {
                    PDDocument d = Loader.loadPDF(b);
                    open.add(d);
                    merger.appendDocument(target, d);
                }
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                target.save(out);
                return out.toByteArray();
            } finally {
                for (PDDocument d : open) {
                    d.close();
                }
            }
        }
    }

    private static void set(PDField f, String value) throws IOException {
        boolean truthy = value != null && !value.isBlank() && !Set.of("false", "0", "no", "nee", "non").contains(value.toLowerCase(Locale.ROOT));
        if (f instanceof PDCheckBox cb) {
            if (truthy) {
                cb.check();
            } else {
                cb.unCheck();
            }
        } else if (f instanceof PDRadioButton rb) {
            if (value != null && rb.getOnValues().contains(value)) {
                rb.setValue(value);
            }
        } else if (f instanceof PDChoice ch) {
            if (value != null && !value.isBlank()) {
                ch.setValue(value);
            }
        } else if (f instanceof PDTextField tf) {
            String v = value == null ? "" : value;
            if (tf.getMaxLen() > 0 && v.length() > tf.getMaxLen()) {
                v = v.substring(0, tf.getMaxLen());
            }
            try {
                tf.setValue(v);
            } catch (IllegalArgumentException glyphProblem) {
                tf.setValue(stripAccents(v));
            }
        }
    }

    static String stripAccents(String s) {
        return Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}", "").replaceAll("[^\\x20-\\x7E]", "?");
    }

    // ---- mapping suggestions based on field names (NL/FR) ----

    private static final Map<String, String> HINTS = new LinkedHashMap<>();

    static {
        // order matters: more specific first
        HINTS.put("voornaam|prenom|firstname", "applicant.firstName");
        HINTS.put("geboorteplaats|lieu.?de.?naissance|lieunaiss", "applicant.birthPlace");
        HINTS.put("geboortedatum|geboorte|date.?de.?naissance|naissance|datenaiss", "applicant.birthDate");
        HINTS.put("rijksregister|registre.?national|nrn|niss|rrn", "applicant.nationalNumber");
        HINTS.put("nationalit", "applicant.nationality");
        HINTS.put("beroep|profession", "applicant.profession");
        HINTS.put("e-?mail|courriel", "applicant.email");
        HINTS.put("gsm|mobiel|portable", "applicant.mobile");
        HINTS.put("telefoon|telephone|tel", "applicant.phone");
        HINTS.put("postcode|code.?postal|cp$", "applicant.postalCode");
        HINTS.put("gemeente|woonplaats|commune|localite|ville", "applicant.city");
        HINTS.put("straat|rue|adres|adresse", "applicant.streetAndNumber");
        HINTS.put("merk|marque", "weapon1.make");
        HINTS.put("model", "weapon1.model");
        HINTS.put("kaliber|calibre", "weapon1.calibre");
        HINTS.put("serie|fabricat|numero.?de.?serie", "weapon1.serialNumber");
        HINTS.put("capaciteit|capacite", "weapon1.capacity");
        HINTS.put("loop|canon", "weapon1.barrelLength");
        HINTS.put("aantal|nombre", "weapons.count");
        HINTS.put("erkenning|agrement|agreation", "seller.approvalNumber");
        HINTS.put("licentie|licence", "sportLicence.number");
        HINTS.put("plaats|lieu|fait.?a", "sign.place");
        HINTS.put("datum|date", "sign.date");
        HINTS.put("naam|nom|name", "applicant.lastName");
    }

    static String suggest(String fieldName, String type) {
        if (!"text".equals(type)) {
            return null;
        }
        String n = stripAccents(fieldName).toLowerCase(Locale.ROOT);
        for (Map.Entry<String, String> h : HINTS.entrySet()) {
            if (java.util.regex.Pattern.compile(h.getKey()).matcher(n).find()) {
                return h.getValue();
            }
        }
        return null;
    }
}
