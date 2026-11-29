package com.pleysje.service;

import com.pleysje.domain.Enums.ActionType;
import com.pleysje.domain.Enums.LegalBasis;
import com.pleysje.domain.Enums.WeaponCategory;
import com.pleysje.domain.Enums.WeaponStatus;
import com.pleysje.web.ApiException;
import com.pleysje.web.Dtos.WeaponDto;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.DateUtil;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.springframework.stereotype.Service;

/**
 * Reads an existing weapon list from Excel (.xlsx/.xls) or CSV. Columns are recognised by their header in
 * Dutch, French or English; the result is shown to the user before anything is saved.
 */
@Service
public class ImportService {

    public record Preview(List<String> headers, Map<String, String> recognised, List<WeaponDto> weapons, List<String> warnings) {
    }

    private static final Map<String, String[]> SYNONYMS = new LinkedHashMap<>();

    static {
        SYNONYMS.put("make", new String[]{"merk", "marque", "make", "brand", "fabrikant", "fabricant", "manufacturer"});
        SYNONYMS.put("model", new String[]{"model", "modele", "type model"});
        SYNONYMS.put("calibre", new String[]{"kaliber", "calibre", "caliber", "kal"});
        SYNONYMS.put("serialNumber", new String[]{"serienummer", "serie", "serial", "numero de serie", "n de serie", "fabricatienummer", "nr"});
        SYNONYMS.put("category", new String[]{"soort", "categorie", "category", "type", "aard", "nature", "wapen", "arme"});
        SYNONYMS.put("actionType", new String[]{"werking", "systeem", "action", "fonctionnement", "mechanisme"});
        SYNONYMS.put("capacity", new String[]{"capaciteit", "capacite", "capacity", "magazijn"});
        SYNONYMS.put("barrelLengthMm", new String[]{"loop", "lengte loop", "canon", "longueur canon", "barrel"});
        SYNONYMS.put("acquiredOn", new String[]{"aankoopdatum", "datum aankoop", "gekocht op", "date d achat", "achete le", "purchase date", "acquired"});
        SYNONYMS.put("acquiredFrom", new String[]{"gekocht bij", "verkoper", "wapenhandel", "vendeur", "armurier", "seller", "bought from"});
        SYNONYMS.put("purchasePrice", new String[]{"prijs", "aankoopprijs", "prix", "price"});
        SYNONYMS.put("licence", new String[]{"vergunning", "model 4", "autorisation", "licence", "license"});
        SYNONYMS.put("notes", new String[]{"opmerking", "opmerkingen", "notities", "notes", "remarques", "commentaire"});
    }

    public Preview preview(byte[] bytes, String fileName) {
        List<List<String>> rows = fileName != null && fileName.toLowerCase(Locale.ROOT).endsWith(".csv")
                ? csv(bytes) : excel(bytes);
        if (rows.isEmpty()) {
            throw ApiException.bad("import_empty", "The file is empty");
        }
        // header row: the first row in the first 5 that recognises at least 2 columns
        int headerRow = 0;
        Map<Integer, String> columns = Map.of();
        for (int i = 0; i < Math.min(5, rows.size()); i++) {
            Map<Integer, String> c = recognise(rows.get(i));
            if (c.size() > columns.size()) {
                columns = c;
                headerRow = i;
            }
        }
        if (!columns.containsValue("make")) {
            throw ApiException.bad("import_no_make", "No column for the make (merk / marque / make) found");
        }
        List<String> headers = rows.get(headerRow);
        Map<String, String> recognised = new LinkedHashMap<>();
        columns.forEach((i, field) -> recognised.put(headers.get(i), field));
        List<WeaponDto> out = new ArrayList<>();
        List<String> warnings = new ArrayList<>();
        for (int r = headerRow + 1; r < rows.size() && out.size() < 1000; r++) {
            List<String> row = rows.get(r);
            Map<String, String> v = new LinkedHashMap<>();
            columns.forEach((i, field) -> v.put(field, i < row.size() ? row.get(i).trim() : ""));
            String make = v.getOrDefault("make", "");
            if (make.isBlank()) {
                continue;
            }
            String notes = v.getOrDefault("notes", "");
            if (!v.getOrDefault("licence", "").isBlank()) {
                notes = (notes.isBlank() ? "" : notes + "\n") + "Vergunning: " + v.get("licence");
            }
            out.add(new WeaponDto(null, category(v.get("category")), action(v.get("actionType"), v.get("category")),
                    cut(make, 100), cut(v.get("model"), 100), cut(v.get("calibre"), 50), cut(v.get("serialNumber"), 100),
                    integer(v.get("capacity")), integer(v.get("barrelLengthMm")), null, WeaponStatus.OWNED,
                    v.getOrDefault("licence", "").isBlank() ? null : LegalBasis.MODEL4, date(v.get("acquiredOn"), warnings, r + 1),
                    cut(v.get("acquiredFrom"), 200), null, null, blankToNull(notes), null, false, false, null,
                    money(v.get("purchasePrice")), null, null, null, null));
        }
        return new Preview(headers, recognised, out, warnings);
    }

    private static Map<Integer, String> recognise(List<String> header) {
        Map<Integer, String> found = new LinkedHashMap<>();
        for (int i = 0; i < header.size(); i++) {
            String h = norm(header.get(i));
            if (h.isEmpty()) {
                continue;
            }
            outer:
            for (Map.Entry<String, String[]> e : SYNONYMS.entrySet()) {
                if (found.containsValue(e.getKey())) {
                    continue;
                }
                for (String syn : e.getValue()) {
                    if (h.equals(syn) || h.startsWith(syn + " ") || (syn.length() > 4 && h.contains(syn))) {
                        found.put(i, e.getKey());
                        break outer;
                    }
                }
            }
        }
        return found;
    }

    private static List<List<String>> excel(byte[] bytes) {
        try (Workbook wb = WorkbookFactory.create(new ByteArrayInputStream(bytes))) {
            Sheet sheet = wb.getSheetAt(0);
            DataFormatter fmt = new DataFormatter(Locale.ROOT);
            List<List<String>> rows = new ArrayList<>();
            for (Row row : sheet) {
                List<String> cells = new ArrayList<>();
                for (int c = 0; c < Math.max(0, row.getLastCellNum()); c++) {
                    Cell cell = row.getCell(c);
                    if (cell == null) {
                        cells.add("");
                    } else if (cell.getCellType() == org.apache.poi.ss.usermodel.CellType.NUMERIC && DateUtil.isCellDateFormatted(cell)) {
                        cells.add(cell.getDateCellValue().toInstant().atZone(ZoneId.systemDefault()).toLocalDate().toString());
                    } else {
                        cells.add(fmt.formatCellValue(cell));
                    }
                }
                rows.add(cells);
            }
            return rows;
        } catch (IOException | RuntimeException e) {
            throw ApiException.bad("import_unreadable", "This file could not be read as Excel or CSV");
        }
    }

    static List<List<String>> csv(byte[] bytes) {
        String text = new String(bytes, StandardCharsets.UTF_8).replace("﻿", "");
        String first = text.lines().findFirst().orElse("");
        char sep = first.chars().filter(ch -> ch == ';').count() >= first.chars().filter(ch -> ch == ',').count() ? ';' : ',';
        List<List<String>> rows = new ArrayList<>();
        List<String> row = new ArrayList<>();
        StringBuilder cell = new StringBuilder();
        boolean quoted = false;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (quoted) {
                if (c == '"' && i + 1 < text.length() && text.charAt(i + 1) == '"') {
                    cell.append('"');
                    i++;
                } else if (c == '"') {
                    quoted = false;
                } else {
                    cell.append(c);
                }
            } else if (c == '"') {
                quoted = true;
            } else if (c == sep) {
                row.add(cell.toString());
                cell.setLength(0);
            } else if (c == '\n' || c == '\r') {
                if (c == '\r' && i + 1 < text.length() && text.charAt(i + 1) == '\n') {
                    i++;
                }
                row.add(cell.toString());
                cell.setLength(0);
                rows.add(row);
                row = new ArrayList<>();
            } else {
                cell.append(c);
            }
        }
        if (!cell.isEmpty() || !row.isEmpty()) {
            row.add(cell.toString());
            rows.add(row);
        }
        return rows;
    }

    static WeaponCategory category(String s) {
        String n = norm(s);
        if (n.contains("revolver")) return WeaponCategory.REVOLVER;
        if (n.contains("pistol") || n.contains("pistool")) return WeaponCategory.PISTOL;
        if (n.contains("karabijn") || n.contains("carabine") || n.contains("carbine")) return WeaponCategory.CARBINE;
        if (n.contains("hagel") || n.contains("shotgun") || n.contains("lisse") || n.contains("tweeloop") || n.contains("juxtapose")
                || n.contains("superpose")) return WeaponCategory.SHOTGUN;
        if (n.contains("zwartkruit") || n.contains("poudre noire") || n.contains("black powder")) return WeaponCategory.BLACK_POWDER;
        if (n.contains("lucht") || n.contains("air")) return WeaponCategory.AIR_WEAPON;
        if (n.contains("geweer") || n.contains("fusil") || n.contains("rifle")) return WeaponCategory.RIFLE;
        return n.isEmpty() ? WeaponCategory.OTHER : WeaponCategory.OTHER;
    }

    static ActionType action(String s, String category) {
        String n = norm(s) + " " + norm(category);
        if (n.contains("half") || n.contains("semi")) return ActionType.SEMI_AUTOMATIC;
        if (n.contains("grendel") || n.contains("verrou") || n.contains("bolt")) return ActionType.BOLT_ACTION;
        if (n.contains("hefboom") || n.contains("levier") || n.contains("lever")) return ActionType.LEVER_ACTION;
        if (n.contains("pomp") || n.contains("pump")) return ActionType.PUMP_ACTION;
        if (n.contains("kantel") || n.contains("bascul") || n.contains("break")) return ActionType.BREAK_ACTION;
        if (n.contains("enkelschot") || n.contains("un coup") || n.contains("single")) return ActionType.SINGLE_SHOT;
        if (n.contains("revolver")) return ActionType.REVOLVER;
        return null;
    }

    private static final List<DateTimeFormatter> DATES = List.of(DateTimeFormatter.ISO_LOCAL_DATE,
            DateTimeFormatter.ofPattern("d/M/yyyy"), DateTimeFormatter.ofPattern("d-M-yyyy"), DateTimeFormatter.ofPattern("d.M.yyyy"),
            DateTimeFormatter.ofPattern("d/M/yy"));

    private static LocalDate date(String s, List<String> warnings, int row) {
        if (s == null || s.isBlank()) {
            return null;
        }
        for (DateTimeFormatter f : DATES) {
            try {
                return LocalDate.parse(s.trim(), f);
            } catch (RuntimeException ignored) {
                // next format
            }
        }
        warnings.add("row " + row + ": date '" + s + "' not recognised");
        return null;
    }

    private static Integer integer(String s) {
        if (s == null) {
            return null;
        }
        String d = s.replaceAll("[^0-9]", "");
        if (d.isEmpty() || d.length() > 5) {
            return null;
        }
        return Integer.parseInt(d);
    }

    private static BigDecimal money(String s) {
        if (s == null || s.isBlank()) {
            return null;
        }
        String d = s.replaceAll("[^0-9,.]", "");
        if (d.contains(",") && d.contains(".")) {
            d = d.replace(".", "").replace(",", ".");
        } else {
            d = d.replace(",", ".");
        }
        try {
            return new BigDecimal(d);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static String norm(String s) {
        if (s == null) {
            return "";
        }
        return Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9 ]", " ").replaceAll("\\s+", " ").trim();
    }

    private static String cut(String s, int max) {
        if (s == null || s.isBlank()) {
            return null;
        }
        return s.length() > max ? s.substring(0, max) : s;
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s;
    }
}
