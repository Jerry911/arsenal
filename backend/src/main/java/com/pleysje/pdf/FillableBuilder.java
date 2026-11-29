package com.pleysje.pdf;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.cos.COSName;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.PDResources;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.pdfbox.pdmodel.interactive.annotation.PDAnnotationWidget;
import org.apache.pdfbox.pdmodel.interactive.annotation.PDAppearanceCharacteristicsDictionary;
import org.apache.pdfbox.pdmodel.interactive.annotation.PDAppearanceDictionary;
import org.apache.pdfbox.pdmodel.interactive.annotation.PDAppearanceEntry;
import org.apache.pdfbox.pdmodel.interactive.annotation.PDAppearanceStream;
import org.apache.pdfbox.pdmodel.interactive.form.PDAcroForm;
import org.apache.pdfbox.pdmodel.interactive.form.PDCheckBox;
import org.apache.pdfbox.pdmodel.interactive.form.PDField;
import org.apache.pdfbox.pdmodel.interactive.form.PDTextField;

/**
 * Turns a flat (non-fillable) official form into a fillable one by adding form fields at fixed positions.
 * Used for the bundled province forms that are only published as plain PDFs: the positions live next to the
 * PDF in a JSON file, so the official PDF itself stays untouched in the repository.
 */
public final class FillableBuilder {

    private FillableBuilder() {
    }

    /**
     * One field to add. {@code rect} is {x1, y1, x2, y2} in PDF points from the bottom-left corner of the page;
     * {@code page} counts from 1. {@code fontSize} 0 means "fit the box".
     */
    public record FieldSpec(String name, String type, int page, float[] rect, Float fontSize, Boolean multiline) {

        public boolean checkbox() {
            return "checkbox".equals(type);
        }
    }

    public static byte[] addFields(byte[] pdf, List<FieldSpec> specs) throws IOException {
        try (PDDocument doc = Loader.loadPDF(pdf)) {
            PDAcroForm form = doc.getDocumentCatalog().getAcroForm();
            if (form == null) {
                form = new PDAcroForm(doc);
                doc.getDocumentCatalog().setAcroForm(form);
            }
            PDResources dr = form.getDefaultResources();
            if (dr == null) {
                dr = new PDResources();
                form.setDefaultResources(dr);
            }
            dr.put(COSName.getPDFName("Helv"), new PDType1Font(Standard14Fonts.FontName.HELVETICA));
            dr.put(COSName.getPDFName("ZaDb"), new PDType1Font(Standard14Fonts.FontName.ZAPF_DINGBATS));
            form.setDefaultAppearance("/Helv 0 Tf 0 g");

            List<PDField> fields = new ArrayList<>(form.getFields());
            for (FieldSpec s : specs) {
                if (form.getField(s.name()) != null) {
                    throw new IllegalArgumentException("Duplicate field name: " + s.name());
                }
                if (s.page() < 1 || s.page() > doc.getNumberOfPages()) {
                    throw new IllegalArgumentException("Field " + s.name() + ": page " + s.page() + " does not exist");
                }
                PDPage page = doc.getPage(s.page() - 1);
                PDRectangle r = new PDRectangle(s.rect()[0], s.rect()[1], s.rect()[2] - s.rect()[0], s.rect()[3] - s.rect()[1]);
                PDField field = s.checkbox() ? checkbox(doc, form, s.name(), r) : text(form, s, r);
                PDAnnotationWidget w = field.getWidgets().getFirst();
                w.setRectangle(r);
                w.setPage(page);
                w.setPrinted(true);
                page.getAnnotations().add(w);
                fields.add(field);
            }
            form.setFields(fields);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            doc.save(out);
            return out.toByteArray();
        }
    }

    /**
     * Gives text fields that size their text automatically ("0 Tf") a fixed size instead: auto-sized text in low boxes
     * comes out tiny in most viewers.
     */
    public static byte[] fixAutoFontSize(byte[] pdf, float size) throws IOException {
        try (PDDocument doc = Loader.loadPDF(pdf)) {
            PDAcroForm form = doc.getDocumentCatalog().getAcroForm();
            if (form == null) {
                return pdf;
            }
            for (PDField f : form.getFieldTree()) {
                if (f instanceof PDTextField tf && !tf.isMultiline()) {
                    String da = tf.getDefaultAppearance();
                    if (da != null && da.matches(".*\\s0(\\.0+)?\\s+Tf.*")) {
                        tf.setDefaultAppearance(da.replaceFirst("\\s0(\\.0+)?\\s+Tf", " " + fmt(size) + " Tf"));
                    }
                }
            }
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            doc.save(out);
            return out.toByteArray();
        }
    }

    private static PDField text(PDAcroForm form, FieldSpec s, PDRectangle r) {
        PDTextField f = new PDTextField(form);
        f.setPartialName(s.name());
        float size = s.fontSize() == null ? 0 : s.fontSize();
        f.setDefaultAppearance("/Helv " + fmt(size) + " Tf 0 g");
        f.setMultiline(Boolean.TRUE.equals(s.multiline()));
        f.setDoNotSpellCheck(true);
        return f;
    }

    private static PDField checkbox(PDDocument doc, PDAcroForm form, String name, PDRectangle r) throws IOException {
        PDCheckBox cb = new PDCheckBox(form);
        cb.setPartialName(name);
        PDAnnotationWidget w = cb.getWidgets().getFirst();
        PDAppearanceCharacteristicsDictionary mk = new PDAppearanceCharacteristicsDictionary(new org.apache.pdfbox.cos.COSDictionary());
        mk.setNormalCaption("4"); // ZapfDingbats check mark
        w.setAppearanceCharacteristics(mk);

        PDAppearanceDictionary ap = new PDAppearanceDictionary();
        org.apache.pdfbox.cos.COSDictionary normal = new org.apache.pdfbox.cos.COSDictionary();
        normal.setItem(COSName.getPDFName("Yes"), checkStream(doc, r, true));
        normal.setItem(COSName.Off, checkStream(doc, r, false));
        ap.setNormalAppearance(new PDAppearanceEntry(normal));
        w.setAppearance(ap);
        w.setAppearanceState("Off");
        cb.getCOSObject().setItem(COSName.V, COSName.Off);
        cb.getCOSObject().setString(COSName.DA, "/ZaDb 0 Tf 0 g");
        return cb;
    }

    private static PDAppearanceStream checkStream(PDDocument doc, PDRectangle r, boolean on) throws IOException {
        PDAppearanceStream s = new PDAppearanceStream(doc);
        s.setBBox(new PDRectangle(r.getWidth(), r.getHeight()));
        s.setResources(new PDResources());
        if (on) {
            try (PDPageContentStream cs = new PDPageContentStream(doc, s)) {
                // a bold "X" drawn with lines: needs no font and looks like a hand-made cross
                float m = Math.min(r.getWidth(), r.getHeight()) * 0.18f;
                cs.setLineWidth(Math.max(0.8f, Math.min(r.getWidth(), r.getHeight()) * 0.12f));
                cs.moveTo(m, m);
                cs.lineTo(r.getWidth() - m, r.getHeight() - m);
                cs.moveTo(m, r.getHeight() - m);
                cs.lineTo(r.getWidth() - m, m);
                cs.stroke();
            }
        }
        return s;
    }

    private static String fmt(float f) {
        return f == Math.floor(f) ? String.valueOf((int) f) : String.valueOf(f);
    }
}
