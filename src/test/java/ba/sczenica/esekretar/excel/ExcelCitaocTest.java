package ba.sczenica.esekretar.excel;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** ESK-26: čitanje i pisanje prate kolone iz SRS §8.2. */
class ExcelCitaocTest {

    @TempDir
    Path folder;

    @Test
    void primjerRedaSeProcita() throws Exception {
        ExcelRed izvor = primjer();
        Path fajl = folder.resolve("evidencija.xlsx");
        ExcelPisac.zapisi(fajl, List.of(izvor), List.of());

        List<ExcelRed> redovi = ExcelCitaoc.procitaj(fajl);
        assertEquals(1, redovi.size());
        ExcelRed red = redovi.getFirst();
        assertEquals("Genjac", red.prezime());
        assertEquals("Ime oca", red.imeRoditelja());
        assertEquals("Emir", red.ime());
        assertEquals("ZDK", red.kanton());
        assertEquals("Visoko", red.opcina());
        assertEquals("M", red.spol());
        assertEquals("061111111", red.telefoniRoditelja().getFirst());
        assertEquals(0, new BigDecimal("165.00").compareTo(red.uplate().get(10)));
        assertEquals(0, new BigDecimal("165.00").compareTo(red.uplate().get(11)));
        assertTrue(red.ljekarsko());
        assertTrue(red.fakultetsko());
    }

    @Test
    void prazanJmbgOstajePrazanZaValidaciju() throws Exception {
        ExcelRed izvor = primjer();
        izvor.jmbg(null);
        Path fajl = folder.resolve("bez-jmbg.xlsx");
        ExcelPisac.zapisi(fajl, List.of(izvor), List.of());

        ExcelRed red = ExcelCitaoc.procitaj(fajl).getFirst();
        assertEquals(null, red.jmbg());
        assertTrue(Files.size(fajl) > 0);
    }

    private static ExcelRed primjer() {
        ExcelRed red = new ExcelRed(2, false);
        red.prezime("Genjac");
        red.imeRoditelja("Ime oca");
        red.ime("Emir");
        red.telefoniRoditelja(List.of("061111111", "062222222"));
        red.kanton("ZDK");
        red.opcina("Visoko");
        red.adresa("Ulica 1");
        red.spol("M");
        red.email("emir@example.ba");
        red.telefon("061000000");
        red.brojUgovora("09-130-820-385/26");
        red.fakultet("Politehnički fakultet");
        red.godinaStudija("III");
        red.jmbg("1234567890123");
        red.brojLicne("04ABC1234");
        red.soba("19");
        red.brojKartice("2691");
        red.ljekarsko(true);
        red.fakultetsko(true);
        red.uplate().put(10, new BigDecimal("165.00"));
        red.uplate().put(11, new BigDecimal("165.00"));
        return red;
    }
}
