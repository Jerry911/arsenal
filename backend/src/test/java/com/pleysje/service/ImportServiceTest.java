package com.pleysje.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.pleysje.domain.Enums.ActionType;
import com.pleysje.domain.Enums.LegalBasis;
import com.pleysje.domain.Enums.WeaponCategory;
import com.pleysje.web.ApiException;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;

class ImportServiceTest {

    final ImportService importer = new ImportService();

    static byte[] xlsx(Object[][] rows) throws Exception {
        try (XSSFWorkbook wb = new XSSFWorkbook()) {
            var sheet = wb.createSheet("Wapens");
            var dateStyle = wb.createCellStyle();
            dateStyle.setDataFormat(wb.getCreationHelper().createDataFormat().getFormat("dd/mm/yyyy"));
            for (int r = 0; r < rows.length; r++) {
                var row = sheet.createRow(r);
                for (int c = 0; c < rows[r].length; c++) {
                    Object v = rows[r][c];
                    var cell = row.createCell(c);
                    if (v instanceof Number n) {
                        cell.setCellValue(n.doubleValue());
                    } else if (v instanceof LocalDate d) {
                        cell.setCellValue(d);
                        cell.setCellStyle(dateStyle);
                    } else if (v != null) {
                        cell.setCellValue(v.toString());
                    }
                }
            }
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            wb.write(out);
            return out.toByteArray();
        }
    }

    @Test
    void excelWithTitleRowAndFrenchHeaders() throws Exception {
        byte[] file = xlsx(new Object[][]{
                {"Mes armes"},
                {"Marque", "Modèle", "Calibre", "N° de série", "Type", "Date d'achat", "Prix", "Autorisation"},
                {"Smith & Wesson", "686", ".357 Mag", "SW123", "Revolver", LocalDate.of(2018, 5, 4), 1100, "M4-778"},
                {"", "", "", "", "", "", "", ""},
                {"Ruger", "10/22", ".22 LR", 445566, "Carabine semi-automatique", null, null, null}});
        var p = importer.preview(file, "armes.xlsx");
        assertThat(p.recognised()).containsEntry("Marque", "make").containsEntry("Calibre", "calibre");
        assertThat(p.weapons()).hasSize(2);
        var sw = p.weapons().getFirst();
        assertThat(sw.category()).isEqualTo(WeaponCategory.REVOLVER);
        assertThat(sw.acquiredOn()).isEqualTo(LocalDate.of(2018, 5, 4));
        assertThat(sw.purchasePrice()).isEqualByComparingTo("1100");
        assertThat(sw.legalBasis()).isEqualTo(LegalBasis.MODEL4);
        assertThat(sw.notes()).contains("M4-778");
        var ruger = p.weapons().get(1);
        assertThat(ruger.category()).isEqualTo(WeaponCategory.CARBINE);
        assertThat(ruger.actionType()).isEqualTo(ActionType.SEMI_AUTOMATIC);
        assertThat(ruger.serialNumber()).isEqualTo("445566");
    }

    @Test
    void englishCsvWithCommasAndUnknownDate() {
        String csv = "Make,Model,Caliber,Serial,Type,Purchase date\nCZ,Shadow 2,9mm,\"A,1\",pistol,someday\n";
        var p = importer.preview(csv.getBytes(StandardCharsets.UTF_8), "list.csv");
        assertThat(p.weapons()).singleElement().satisfies(w -> {
            assertThat(w.serialNumber()).isEqualTo("A,1");
            assertThat(w.category()).isEqualTo(WeaponCategory.PISTOL);
            assertThat(w.acquiredOn()).isNull();
        });
        assertThat(p.warnings()).singleElement().asString().contains("someday");
    }

    @Test
    void fileWithoutMakeColumnIsRefused() {
        assertThatThrownBy(() -> importer.preview("A;B\n1;2\n".getBytes(StandardCharsets.UTF_8), "x.csv"))
                .isInstanceOf(ApiException.class).hasMessageContaining("make");
    }

    @Test
    void garbageIsRefused() {
        assertThatThrownBy(() -> importer.preview(new byte[]{1, 2, 3, 4}, "x.xlsx")).isInstanceOf(ApiException.class);
    }

    @Test
    void categoryAndActionWords() {
        assertThat(ImportService.category("Hagelgeweer superposé")).isEqualTo(WeaponCategory.SHOTGUN);
        assertThat(ImportService.category("Zwartkruit revolver")).isEqualTo(WeaponCategory.REVOLVER);
        assertThat(ImportService.category("fusil à verrou")).isEqualTo(WeaponCategory.RIFLE);
        assertThat(ImportService.action("", "geweer met grendel")).isEqualTo(ActionType.BOLT_ACTION);
        assertThat(ImportService.action("pompe", "")).isEqualTo(ActionType.PUMP_ACTION);
    }
}
