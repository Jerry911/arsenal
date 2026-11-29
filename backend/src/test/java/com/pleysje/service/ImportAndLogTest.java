package com.pleysje.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.pleysje.domain.Enums.ActionType;
import com.pleysje.domain.Enums.ListingCategory;
import com.pleysje.domain.Enums.WeaponCategory;
import com.pleysje.domain.Listing;
import com.pleysje.domain.Wish;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

class ImportAndLogTest {

    @Test
    void csvImportRecognisesDutchHeaders() {
        String csv = "Merk;Model;Kaliber;Serienummer;Soort;Aankoopdatum;Prijs\n"
                + "Glock;17;9x19;ABC1;Pistool halfautomatisch;12/03/2021;\"€ 650,00\"\n"
                + "Tikka;T3x;.308 Win;\"X;2\";Grendelgeweer;2020-01-05;1.250,50\n";
        var p = new ImportService().preview(csv.getBytes(StandardCharsets.UTF_8), "wapens.csv");
        assertThat(p.weapons()).hasSize(2);
        assertThat(p.weapons().get(0).category()).isEqualTo(WeaponCategory.PISTOL);
        assertThat(p.weapons().get(0).actionType()).isEqualTo(ActionType.SEMI_AUTOMATIC);
        assertThat(p.weapons().get(0).acquiredOn()).hasToString("2021-03-12");
        assertThat(p.weapons().get(0).purchasePrice()).isEqualByComparingTo("650.00");
        assertThat(p.weapons().get(1).serialNumber()).isEqualTo("X;2");
        assertThat(p.weapons().get(1).actionType()).isEqualTo(ActionType.BOLT_ACTION);
        assertThat(p.weapons().get(1).purchasePrice()).isEqualByComparingTo("1250.50");
    }

    @Test
    void wishMatchesKeywordsCalibreAndPrice() {
        Wish w = new Wish();
        w.ownerId = 1L;
        w.keywords = "glock 17";
        w.calibre = "9 mm";
        w.maxPrice = new BigDecimal("500");
        Listing l = new Listing();
        l.ownerId = 2L;
        l.category = ListingCategory.PART_FREE;
        l.title = "Glock 17 magazijnen";
        l.calibre = "9mm";
        l.price = new BigDecimal("40");
        assertThat(w.matches(l)).isTrue();
        l.price = new BigDecimal("900");
        assertThat(w.matches(l)).isFalse();
        l.price = null;
        l.ownerId = 1L; // own listing
        assertThat(w.matches(l)).isFalse();
    }
}
