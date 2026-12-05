package ba.sczenica.esekretar.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import ba.sczenica.esekretar.model.Spol;
import ba.sczenica.esekretar.model.Student;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

/** Z-03: opis izmjene sadrži samo polja koja su se promijenila. */
class IzmjeneTest {

    @Test
    void samoPromijenjenaPolja() {
        String opis = new Izmjene()
                .polje("iznos", new BigDecimal("165.00"), new BigDecimal("165"))
                .polje("datum", LocalDate.of(2026, 11, 5), LocalDate.of(2026, 11, 6))
                .polje("priznanica", "", null)
                .polje("aktivan", true, false)
                .tekst("napomena", "stara", "nova")
                .opis("Izmijenjena uplata");
        assertEquals("Izmijenjena uplata: datum: 05.11.2026. → 06.11.2026.; aktivan: da → ne; napomena izmijenjena",
                opis);
    }

    @Test
    void bezPromjena() {
        assertEquals("Izmijenjena soba 12 (bez promjena podataka)", new Izmjene().polje("broj", "12", "12")
                .opis("Izmijenjena soba 12"));
    }

    @Test
    void praznoIIznos() {
        assertEquals("(prazno)", Izmjene.prikaz(" "));
        assertEquals("165,50", Izmjene.prikaz(new BigDecimal("165.50")));
    }

    @Test
    void prikazSeCitaSamoKadSeRazlikuje() {
        String opis = new Izmjene()
                .polje("kanton", 1L, 1L, id -> { throw new AssertionError("ne treba čitati"); })
                .polje("kanton", 1L, 2L, id -> id == 1L ? "Zeničko-dobojski" : "Sarajevski")
                .opis("x");
        assertEquals("x: kanton: Zeničko-dobojski → Sarajevski", opis);
    }

    @Test
    void izmjeneStudenta() {
        Student stari = new Student();
        stari.setIme("Amra");
        stari.setPrezime("Hodžić");
        stari.setSpol(Spol.Z);
        stari.setTelefon(null);
        Student novi = new Student();
        novi.setIme("Amra");
        novi.setPrezime("Hodžić");
        novi.setSpol(Spol.Z);
        novi.setTelefon("061 123 456");
        String opis = StudentService.izmjene(stari, novi, String::valueOf).opis("Izmijenjen student");
        assertEquals("Izmijenjen student: telefon: (prazno) → 061 123 456", opis);
        assertTrue(StudentService.izmjene(null, novi, String::valueOf).prazno());
    }
}
