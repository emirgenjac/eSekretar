package ba.sczenica.esekretar.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import ba.sczenica.esekretar.service.ValidacijaException;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class UnosFormatTest {

    @Test
    void parsiraIznosUDomacemFormatu() {
        assertEquals(new BigDecimal("165"), UnosFormat.parseIznos("165"));
        assertEquals(new BigDecimal("165.00"), UnosFormat.parseIznos("165,00"));
        assertEquals(new BigDecimal("1165.50"), UnosFormat.parseIznos("1.165,50 KM"));
        assertEquals(new BigDecimal("165.5"), UnosFormat.parseIznos("165.5"));
        assertNull(UnosFormat.parseIznos("  "));
        assertThrows(ValidacijaException.class, () -> UnosFormat.parseIznos("abc"));
    }

    @Test
    void tackaSaTriCifreJeRazdvajanjeHiljada() {
        assertEquals(0, new BigDecimal("1500").compareTo(UnosFormat.parseIznos("1.500")));
        assertEquals(0, new BigDecimal("2000").compareTo(UnosFormat.parseIznos("2.000")));
        assertEquals(0, new BigDecimal("1500").compareTo(UnosFormat.parseIznos("1.500 KM")));
        assertEquals(0, new BigDecimal("1234567").compareTo(UnosFormat.parseIznos("1.234.567")));
        assertEquals(0, new BigDecimal("1500.5").compareTo(UnosFormat.parseIznos("1.500,50")));
        assertEquals(0, new BigDecimal("1500").compareTo(UnosFormat.parseIznos("1 500")));
    }

    @Test
    void tackaSaJednomIliDvijeCifreJeDecimalna() {
        assertEquals(new BigDecimal("165.50"), UnosFormat.parseIznos("165.50"));
        assertEquals(new BigDecimal("1.5"), UnosFormat.parseIznos("1.5"));
        assertEquals(new BigDecimal("165.5"), UnosFormat.parseIznos("165,5"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"1e3", "+165", "-165", "1.5000", "1.50.0", "12.34,5", "1,500.00", "165,555",
        "1,5.0", ",5", "5,", ".5", "1..500", "0x10", "1.500.5", "165 KM KM5"})
    void ostaliObliciNisuIspravanIznos(String tekst) {
        assertThrows(ValidacijaException.class, () -> UnosFormat.parseIznos(tekst));
    }

    @Test
    void formatiraIznosIDatum() {
        assertEquals("165,00 KM", UnosFormat.km(new BigDecimal("165")));
        assertEquals("1.165,50 KM", UnosFormat.km(new BigDecimal("1165.5")));
        assertEquals("—", UnosFormat.km(null));
        assertEquals("01.10.2026.", UnosFormat.datum(LocalDate.of(2026, 10, 1)));
        assertEquals(LocalDate.of(2026, 10, 1), UnosFormat.datumConverter().fromString("01.10.2026"));
        assertNull(UnosFormat.datumConverter().fromString("32.13.2026."));
    }
}
