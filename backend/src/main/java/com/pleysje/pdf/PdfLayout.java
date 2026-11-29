package com.pleysje.pdf;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDDocumentInformation;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;

/** Shared layout helpers for the PDFs Arsenal generates itself (A4, Helvetica, simple flow layout). */
public abstract class PdfLayout {

    protected static final float MARGIN = 40;
    protected static final float WIDTH = PDRectangle.A4.getWidth() - 2 * MARGIN;
    protected static final Color ACCENT = new Color(0x1f, 0x3a, 0x2e);
    protected static final Color LINE = new Color(0xb8, 0xbd, 0xb8);
    protected static final Color LABEL = new Color(0x55, 0x5b, 0x57);

    protected final PDType1Font regular = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
    protected final PDType1Font bold = new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);

    protected PDDocument doc;
    protected PDPageContentStream cs;
    protected float y;
    protected final List<PDPage> pages = new ArrayList<>();
    protected String lang = "nl";

    /** Creates a document, lets {@code body} draw it, adds footers and returns the bytes. */
    protected byte[] build(String title, String lang, Body body) throws IOException {
        this.lang = lang;
        try (PDDocument document = new PDDocument()) {
            this.doc = document;
            PDDocumentInformation info = new PDDocumentInformation();
            info.setTitle(title);
            info.setCreator("Arsenal");
            document.setDocumentInformation(info);
            newPage();
            body.draw();
            finishPages();
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            document.save(out);
            return out.toByteArray();
        } finally {
            cs = null;
            doc = null;
            pages.clear();
        }
    }

    @FunctionalInterface
    protected interface Body {
        void draw() throws IOException;
    }

    /** Standard header: kingdom, title, legal basis. */
    protected void header(String title, String law) throws IOException {
        text(bold, 9, MARGIN, y, L("kingdom"), LABEL);
        y -= 16;
        y = paragraph(bold, 13, title, MARGIN, y, WIDTH, ACCENT, 16);
        y -= 2;
        if (law != null) {
            text(regular, 8, MARGIN, y, law, LABEL);
            y -= 18;
        }
    }

    /** Addressee box on the right half. */
    protected void addressee(String authority, String address) throws IOException {
        float boxW = WIDTH / 2;
        List<String> to = new ArrayList<>(wrap(bold, 9.5f, authority, boxW - 16));
        if (address != null && !address.isBlank()) {
            for (String line : address.split("\\R")) {
                to.addAll(wrap(bold, 9.5f, line, boxW - 16));
            }
        }
        float boxH = 18 + 12 * to.size();
        ensure(boxH + 8);
        float bx = MARGIN + WIDTH - boxW;
        rect(bx, y - boxH, boxW, boxH, LINE);
        text(regular, 8, bx + 8, y - 12, L("to") + ":", LABEL);
        float ty = y - 25;
        for (String line : to) {
            text(bold, 9.5f, bx + 8, ty, line, Color.BLACK);
            ty -= 12;
        }
        y -= boxH + 16;
    }

    /** A labelled signature box, optionally with a signature image (PNG). */
    protected void signatureBox(float x, float width, String label, byte[] png) throws IOException {
        text(regular, 7.5f, x, y - 2, label.toUpperCase(), LABEL);
        rect(x, y - 62, width, 54, LINE);
        if (png != null && png.length > 0) {
            PDImageXObject img = PDImageXObject.createFromByteArray(doc, png, "signature");
            float maxW = width - 12;
            float maxH = 46;
            float scale = Math.min(maxW / img.getWidth(), maxH / img.getHeight());
            float w = img.getWidth() * scale;
            float h = img.getHeight() * scale;
            cs.drawImage(img, x + 6, y - 58, w, h);
        }
    }

    /** Footer text on every page. */
    protected String footer() {
        return L("footer");
    }

    protected String L(String key) {
        return Labels.t(lang, key);
    }

    protected static String nz(String s) {
        return s == null ? "" : s;
    }

    // ---------- layout helpers ----------

    protected static String join(String a, String b) {
        if (b == null || b.isBlank() || b.equalsIgnoreCase("België") || b.equalsIgnoreCase("Belgique")) {
            return a;
        }
        return a + ", " + b;
    }

    protected void newPage() throws IOException {
        if (cs != null) {
            cs.close();
        }
        PDPage page = new PDPage(PDRectangle.A4);
        doc.addPage(page);
        pages.add(page);
        cs = new PDPageContentStream(doc, page);
        y = PDRectangle.A4.getHeight() - MARGIN;
    }

    protected void ensure(float needed) throws IOException {
        if (y - needed < MARGIN + 40) {
            newPage();
        }
    }

    protected void finishPages() throws IOException {
        cs.close();
        int n = pages.size();
        for (int i = 0; i < n; i++) {
            try (PDPageContentStream c = new PDPageContentStream(doc, pages.get(i), PDPageContentStream.AppendMode.APPEND, true)) {
                cs = c;
                float fy = MARGIN - 4;
                line(MARGIN, fy + 14, MARGIN + WIDTH, fy + 14, LINE);
                paragraph(regular, 6.5f, footer(), MARGIN, fy + 6, WIDTH - 60, LABEL, 8);
                String pg = L("page") + " " + (i + 1) + "/" + n;
                text(regular, 7, MARGIN + WIDTH - regular.getStringWidth(safe(pg)) / 1000 * 7, fy + 6, pg, LABEL);
            }
        }
        cs = null;
    }

    protected void section(String title) throws IOException {
        ensure(40);
        y -= 6;
        cs.setNonStrokingColor(new Color(0xe9, 0xee, 0xe9));
        cs.addRect(MARGIN, y - 16, WIDTH, 18);
        cs.fill();
        text(bold, 10, MARGIN + 6, y - 11, title, ACCENT);
        y -= 24;
    }

    /** A row of labelled value boxes of equal width. */
    protected void row(String[] labels, String[] values) throws IOException {
        float gap = 8;
        float w = (WIDTH - gap * (labels.length - 1)) / labels.length;
        // compute height from wrapped values
        int maxLines = 1;
        List<List<String>> wrapped = new ArrayList<>();
        for (String v : values) {
            List<String> lines = wrap(regular, 10, v == null ? "" : v, w - 10);
            wrapped.add(lines);
            maxLines = Math.max(maxLines, lines.size());
        }
        float h = 14 + 12 * maxLines + 4;
        ensure(h + 4);
        for (int i = 0; i < labels.length; i++) {
            float x = MARGIN + i * (w + gap);
            line(x, y - h, x + w, y - h, LINE);
            text(regular, 7, x + 1, y - 7, labels[i].toUpperCase(), LABEL);
            float ly = y - 20;
            for (String l : wrapped.get(i)) {
                text(bold, 10, x + 3, ly, l, Color.BLACK);
                ly -= 12;
            }
        }
        y -= h + 6;
    }

    protected void weaponTable(List<Model4Payload.WeaponItem> weapons) throws IOException {
        String[] head = {L("nr"), L("type"), L("makeModel"), L("calibre"), L("serial"), L("capacity"), L("barrel")};
        float[] cw = {22, 92, 128, 62, 92, 52, 67};
        float rowH = 26;
        ensure(rowH * 2);
        drawTableRow(head, cw, rowH - 6, true);
        int i = 1;
        for (var w : weapons) {
            String cat = Labels.category(lang, w.category());
            String act = Labels.action(lang, w.actionType());
            String[] cells = {String.valueOf(i++), act.isEmpty() ? cat : cat + " " + act,
                    Model4Data.join(" - ", w.make(), w.model()), nz(w.calibre()), nz(w.serialNumber()),
                    w.capacity() == null ? "" : w.capacity().toString(),
                    w.barrelLengthMm() == null ? "" : w.barrelLengthMm().toString()};
            ensure(rowH);
            drawTableRow(cells, cw, rowH, false);
        }
        y -= 6;
    }

    protected void drawTableRow(String[] cells, float[] cw, float h, boolean header) throws IOException {
        float x = MARGIN;
        if (header) {
            cs.setNonStrokingColor(new Color(0xf4, 0xf6, 0xf4));
            cs.addRect(MARGIN, y - h, WIDTH, h);
            cs.fill();
        }
        for (int c = 0; c < cells.length; c++) {
            rect(x, y - h, cw[c], h, LINE);
            List<String> lines = wrap(header ? regular : bold, header ? 7 : 8.5f, cells[c], cw[c] - 6);
            float ty = y - (header ? 8 : 10);
            for (int k = 0; k < Math.min(2, lines.size()); k++) {
                text(header ? regular : bold, header ? 7 : 8.5f, x + 3, ty, header ? lines.get(k).toUpperCase() : lines.get(k),
                        header ? LABEL : Color.BLACK);
                ty -= 9.5f;
            }
            x += cw[c];
        }
        y -= h;
    }

    protected void checkbox(float x, float by, boolean checked) throws IOException {
        rect(x, by, 9, 9, Color.DARK_GRAY);
        if (checked) {
            cs.setStrokingColor(Color.BLACK);
            cs.setLineWidth(1.2f);
            cs.moveTo(x + 1.5f, by + 1.5f);
            cs.lineTo(x + 7.5f, by + 7.5f);
            cs.moveTo(x + 7.5f, by + 1.5f);
            cs.lineTo(x + 1.5f, by + 7.5f);
            cs.stroke();
            cs.setLineWidth(1f);
        }
    }

    protected void rect(float x, float ry, float w, float h, Color c) throws IOException {
        cs.setStrokingColor(c);
        cs.setLineWidth(0.6f);
        cs.addRect(x, ry, w, h);
        cs.stroke();
    }

    protected void line(float x1, float y1, float x2, float y2, Color c) throws IOException {
        cs.setStrokingColor(c);
        cs.setLineWidth(0.6f);
        cs.moveTo(x1, y1);
        cs.lineTo(x2, y2);
        cs.stroke();
    }

    protected void text(PDType1Font f, float size, float x, float ty, String s, Color c) throws IOException {
        if (s == null || s.isEmpty()) {
            return;
        }
        cs.beginText();
        cs.setFont(f, size);
        cs.setNonStrokingColor(c);
        cs.newLineAtOffset(x, ty);
        cs.showText(safe(s));
        cs.endText();
    }

    protected float paragraph(PDType1Font f, float size, String s, float x, float startY, float width, Color c, float leading)
            throws IOException {
        float ty = startY;
        for (String l : wrap(f, size, s, width)) {
            text(f, size, x, ty, l, c);
            ty -= leading;
        }
        return ty;
    }

    protected List<String> wrap(PDType1Font f, float size, String s, float width) throws IOException {
        List<String> out = new ArrayList<>();
        if (s == null || s.isEmpty()) {
            out.add("");
            return out;
        }
        for (String para : s.split("\\R")) {
            StringBuilder line = new StringBuilder();
            for (String word : para.split(" ")) {
                String candidate = line.isEmpty() ? word : line + " " + word;
                if (width(f, size, candidate) <= width) {
                    line.setLength(0);
                    line.append(candidate);
                } else {
                    if (!line.isEmpty()) {
                        out.add(line.toString());
                    }
                    // hard-break very long words
                    String w = word;
                    while (width(f, size, w) > width && w.length() > 1) {
                        int cut = w.length() - 1;
                        while (cut > 1 && width(f, size, w.substring(0, cut)) > width) {
                            cut--;
                        }
                        out.add(w.substring(0, cut));
                        w = w.substring(cut);
                    }
                    line.setLength(0);
                    line.append(w);
                }
            }
            out.add(line.toString());
        }
        return out;
    }

    protected float width(PDType1Font f, float size, String s) throws IOException {
        return f.getStringWidth(safe(s)) / 1000 * size;
    }

    /** Replaces characters the standard PDF fonts (WinAnsi) cannot show. */
    protected String safe(String s) {
        StringBuilder sb = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (ch == '\t') {
                ch = ' ';
            }
            try {
                regular.encode(String.valueOf(ch));
                sb.append(ch);
            } catch (IllegalArgumentException | IOException e) {
                sb.append('?');
            }
        }
        return sb.toString();
    }

}
