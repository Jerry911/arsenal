package com.pleysje.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.pleysje.domain.Province;
import com.pleysje.web.ApiException;
import org.junit.jupiter.api.Test;

class ValidationTest {

    @Test
    void nationalNumberBefore2000() {
        assertThat(UserService.normaliseNationalNumber("85041212369")).isEqualTo("85.04.12-123.69");
    }

    @Test
    void nationalNumberAfter2000() {
        // born 2001-05-10, 2_000_000_000 prefix rule
        long base = 10510123L;
        long check = 97 - ((2_000_000_000L + base) % 97);
        String nn = "010510123" + String.format("%02d", check);
        assertThat(UserService.normaliseNationalNumber(nn)).startsWith("01.05.10-123.");
    }

    @Test
    void nationalNumberWrongChecksum() {
        assertThatThrownBy(() -> UserService.normaliseNationalNumber("85.04.12-123.45")).isInstanceOf(ApiException.class);
    }

    @Test
    void provinceFromPostalCode() {
        assertThat(Province.fromPostalCode("1000")).isEqualTo(Province.BRUSSELS);
        assertThat(Province.fromPostalCode("1300")).isEqualTo(Province.BRABANT_WALLON);
        assertThat(Province.fromPostalCode("3000")).isEqualTo(Province.VLAAMS_BRABANT);
        assertThat(Province.fromPostalCode("3500")).isEqualTo(Province.LIMBURG);
        assertThat(Province.fromPostalCode("6700")).isEqualTo(Province.LUXEMBOURG);
        assertThat(Province.fromPostalCode("7000")).isEqualTo(Province.HAINAUT);
        assertThat(Province.fromPostalCode("8000")).isEqualTo(Province.WEST_VLAANDEREN);
        assertThat(Province.fromPostalCode("9000")).isEqualTo(Province.OOST_VLAANDEREN);
        assertThat(Province.fromPostalCode("abc")).isNull();
    }
}
