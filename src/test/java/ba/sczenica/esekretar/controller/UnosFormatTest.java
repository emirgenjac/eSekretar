package ba.sczenica.esekretar.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import ba.sczenica.esekretar.service.ValidacijaException;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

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
    void formatiraIznosIDatum() {
        assertEquals("165,00 KM", UnosFormat.km(new BigDecimal("165")));
        assertEquals("1.165,50 KM", UnosFormat.km(new BigDecimal("1165.5")));
        assertEquals("—", UnosFormat.km(null));
        assertEquals("01.10.2026.", UnosFormat.datum(LocalDate.of(2026, 10, 1)));
        assertEquals(LocalDate.of(2026, 10, 1), UnosFormat.datumConverter().fromString("01.10.2026"));
        assertNull(UnosFormat.datumConverter().fromString("32.13.2026."));
    }
}
