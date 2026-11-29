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
                    // one row per option: "field#option" is mapped to a yes/no data key, like a checkbox
                    for (String opt : rb.getOnValues()) {
                        out.add(new FieldInfo(f.getFullyQualifiedName() + OPTION + opt, "radio-option", List.of(opt), null));
                    }
                    continue;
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
            Map<PDRadioButton, String> radios = new LinkedHashMap<>();
            for (Map.Entry<String, String> e : mapping.entrySet()) {
                String source = e.getValue();
                if (source == null || source.isBlank()) {
                    continue;
                }
                String fieldName = e.getKey();
                String option = null;
                PDField f = form.getField(fieldName);
                int hash = fieldName.lastIndexOf(OPTION);
                if (f == null && hash > 0) {
                    f = form.getField(fieldName.substring(0, hash));
                    option = fieldName.substring(hash + 1);
                }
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
                String value = eval(source, data);
                if (option != null) {
                    if (f instanceof PDRadioButton rb && truthy(value) && !radios.containsKey(rb)) {
                        radios.put(rb, option);
                    }
                    continue;
                }
                try {
                    set(f, value);
                } catch (Exception ex) {
                    log.warn("Could not fill field '{}': {}", e.getKey(), ex.getMessage());
                }
            }
            for (Map.Entry<PDRadioButton, String> r : radios.entrySet()) {
                try {
                    r.getKey().setValue(r.getValue());
                } catch (Exception ex) {
                    log.warn("Could not select '{}' in '{}': {}", r.getValue(), r.getKey().getFullyQualifiedName(), ex.getMessage());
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

    /** Separates a radio button group from one of its options in a mapping key: {@code "Type#pistool"}. */
    public static final String OPTION = "#";

    static boolean truthy(String value) {
        return value != null && !value.isBlank() && !Set.of("false", "0", "no", "nee", "non").contains(value.trim().toLowerCase(Locale.ROOT));
    }

    /**
     * Evaluates a mapping value:
     * <ul>
     *   <li>{@code applicant.lastName}: a data key</li>
     *   <li>{@code =text}: literal text</li>
     *   <li>{@code a|b|=text}: the first alternative that is not empty</li>
     *   <li>{@code weapon1.categoryCode[PISTOL=P;REVOLVER=R;*=?]}: translates the value (e.g. to the options of a list box);
     *       {@code *} matches anything else, no match gives an empty value</li>
     *   <li>{@code reason.is.PASSIVE_POSSESSION & weapon1.isLong ? weapon1.summary}: only when every condition before the
     *       {@code ?} has a value (not empty, "0", "false", "nee", ...); {@code !key} means "key has no value"</li>
     * </ul>
     */
    public static String eval(String expression, Map<String, String> data) {
        if (expression == null) {
            return "";
        }
        for (String alt : splitAlternatives(expression)) {
            String v = term(alt.trim(), data);
            if (!v.isBlank()) {
                return v;
            }
        }
        return "";
    }

    private static List<String> splitAlternatives(String expression) {
        List<String> out = new ArrayList<>();
        int depth = 0;
        int start = 0;
        for (int i = 0; i < expression.length(); i++) {
            char c = expression.charAt(i);
            if (c == '[') {
                depth++;
            } else if (c == ']') {
                depth = Math.max(0, depth - 1);
            } else if (c == '|' && depth == 0 && !expression.substring(start, i).trim().startsWith("=")) {
                out.add(expression.substring(start, i));
                start = i + 1;
            }
        }
        out.add(expression.substring(start));
        return out;
    }

    private static String term(String t, Map<String, String> data) {
        int q = t.indexOf(" ? ");
        if (q > 0 && !t.startsWith("=")) {
            for (String cond : t.substring(0, q).split("&")) {
                if (!truthy(term(cond.trim(), data))) {
                    return "";
                }
            }
            return term(t.substring(q + 3).trim(), data);
        }
        if (t.startsWith("=")) {
            return t.substring(1);
        }
        if (t.startsWith("!")) {
            return truthy(term(t.substring(1).trim(), data)) ? "" : "X";
        }
        int open = t.indexOf('[');
        if (open > 0 && t.endsWith("]")) {
            String raw = data.getOrDefault(t.substring(0, open).trim(), "");
            String fallback = "";
            for (String pair : t.substring(open + 1, t.length() - 1).split(";")) {
                int eq = pair.indexOf('=');
                if (eq < 0) {
                    continue;
                }
                String from = pair.substring(0, eq).trim();
                String to = pair.substring(eq + 1);
                if (from.equals("*")) {
                    fallback = to;
                } else if (!raw.isBlank() && from.equalsIgnoreCase(raw.trim())) {
                    return to;
                }
            }
            return raw.isBlank() ? "" : fallback;
        }
        return data.getOrDefault(t, "");
    }

    /**
     * Combines filled copies of one form: the first copy completely, then from every further copy only the given
     * pages (1-based; empty: all pages), inserted after the same pages of the previous copy.
     */
    public static byte[] repeatPages(List<byte[]> copies, List<Integer> pages) throws IOException {
        List<PDDocument> open = new ArrayList<>();
        try {
            PDDocument target = Loader.loadPDF(copies.getFirst());
            open.add(target);
            int count = target.getNumberOfPages();
            List<Integer> repeat = pages.isEmpty()
                    ? java.util.stream.IntStream.rangeClosed(1, count).boxed().toList()
                    : pages.stream().filter(n -> n >= 1 && n <= count).toList();
            PDPage after = target.getPage(repeat.isEmpty() ? count - 1 : repeat.getLast() - 1);
            for (byte[] copy : copies.subList(1, copies.size())) {
                PDDocument src = Loader.loadPDF(copy);
                open.add(src);
                for (int n : repeat) {
                    PDPage page = src.getPage(n - 1);
                    target.getPages().insertAfter(page, after);
                    after = page;
                }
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

    /** Parses "2", "1-2" or "4-9, 11" into page numbers. Blank gives an empty list (meaning all pages). */
    public static List<Integer> pages(String spec) {
        List<Integer> out = new ArrayList<>();
        if (spec == null || spec.isBlank()) {
            return out;
        }
        for (String part : spec.split(",")) {
            String t = part.trim();
            if (t.isEmpty()) {
                continue;
            }
            int dash = t.indexOf('-');
            try {
                if (dash > 0) {
                    int from = Integer.parseInt(t.substring(0, dash).trim());
                    int to = Integer.parseInt(t.substring(dash + 1).trim());
                    for (int i = from; i <= to; i++) {
                        out.add(i);
                    }
                } else {
                    out.add(Integer.parseInt(t));
                }
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("Invalid page list: " + spec);
            }
        }
        return out.stream().distinct().sorted().toList();
    }

    private static void set(PDField f, String value) throws IOException {
        boolean truthy = truthy(value);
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
