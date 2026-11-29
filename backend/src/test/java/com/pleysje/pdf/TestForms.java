package com.pleysje.pdf;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import org.apache.pdfbox.cos.COSName;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDResources;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.pdfbox.pdmodel.interactive.annotation.PDAnnotationWidget;
import org.apache.pdfbox.pdmodel.interactive.form.PDAcroForm;
import org.apache.pdfbox.pdmodel.interactive.form.PDCheckBox;
import org.apache.pdfbox.pdmodel.interactive.form.PDTextField;

/** Builds a small fillable PDF that looks like a province form, for tests. */
public final class TestForms {

    private TestForms() {
    }

    public static byte[] fillableForm() throws IOException {
        try (PDDocument doc = new PDDocument()) {
            PDPage page = new PDPage(PDRectangle.A4);
            doc.addPage(page);
            PDAcroForm form = new PDAcroForm(doc);
            doc.getDocumentCatalog().setAcroForm(form);
            PDResources res = new PDResources();
            res.put(COSName.getPDFName("Helv"), new PDType1Font(Standard14Fonts.FontName.HELVETICA));
            form.setDefaultResources(res);
            form.setDefaultAppearance("/Helv 10 Tf 0 g");
            String[] names = {"Naam", "Voornaam", "Geboortedatum", "Rijksregisternummer", "Straat", "Postcode",
                    "Gemeente", "Merk wapen", "Kaliber", "Serienummer"};
            float y = 780;
            for (String n : names) {
                PDTextField f = new PDTextField(form);
                f.setPartialName(n);
                f.setDefaultAppearance("/Helv 10 Tf 0 g");
                PDAnnotationWidget w = f.getWidgets().getFirst();
                w.setRectangle(new PDRectangle(150, y, 300, 18));
                w.setPage(page);
                page.getAnnotations().add(w);
                form.getFields().add(f);
                y -= 30;
            }
            PDCheckBox cb = new PDCheckBox(form);
            cb.setPartialName("Reden sportschieten");
            PDAnnotationWidget w = cb.getWidgets().getFirst();
            w.setRectangle(new PDRectangle(150, y, 14, 14));
            w.setPage(page);
            page.getAnnotations().add(w);
            form.getFields().add(cb);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            doc.save(out);
            return out.toByteArray();
        }
    }

    /** A small PNG "signature" for tests. */
    public static byte[] png() throws IOException {
        java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(200, 60, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        var g = img.createGraphics();
        g.setColor(java.awt.Color.BLACK);
        g.drawLine(10, 50, 190, 10);
        g.dispose();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        javax.imageio.ImageIO.write(img, "png", out);
        return out.toByteArray();
    }
}
