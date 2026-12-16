package ba.sczenica.esekretar.excel;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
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

    @Test
    void kracaImenaKolonaSekretariceSeProcita() throws Exception {
        Path fajl = folder.resolve("sekretarica.xlsx");
        try (XSSFWorkbook wb = new XSSFWorkbook()) {
            Sheet aktivni = wb.createSheet("Evidencija");
            aktivni.createRow(0).createCell(0).setCellValue("Studentski dom");
            String[] zaglavlje = {
                    "R.br.", "Prezime (Ime oca) Ime", "Tel. roditelja", "Kanton", "Općina", "Spol",
                    "E-mail", "Tel", "Ugovor", "Fakultet", "God.", "Traj.", "Upis", "JMBG", "Lična",
                    "Datum prijave", "Soba", "Zaduženje", "Kartica", "Uvjerenja", "Oktobar", "Novembar"
            };
            Row h = aktivni.createRow(1);
            for (int i = 0; i < zaglavlje.length; i++) {
                h.createCell(i).setCellValue(zaglavlje[i]);
            }
            Row red = aktivni.createRow(2);
            String[] vrijednosti = {
                    "66", "Genjac (Ime oca) Emir", "061111111, 062222222", "ZDK", "Visoko", "M",
                    "emir@example.ba", "061000000", "09-130-820-385/26", "Politehnički fakultet", "III", "4", "2024",
                    "1234567890123", "04ABC1234", "9.9.2026.", "19", "5.10.2026.", "2691", "DA/DA",
                    "165,00 KM", "165,00 KM"
            };
            for (int i = 0; i < vrijednosti.length; i++) {
                red.createCell(i).setCellValue(vrijednosti[i]);
            }
            Sheet razduzeni = wb.createSheet("Razduženi");
            Row hz = razduzeni.createRow(0);
            hz.createCell(0).setCellValue("Prezime (Ime oca) Ime");
            hz.createCell(1).setCellValue("JMBG");
            Row rz = razduzeni.createRow(1);
            rz.createCell(0).setCellValue("Mujkić (Senad) Haris");
            rz.createCell(1).setCellValue("1111111111111");
            try (var out = Files.newOutputStream(fajl)) {
                wb.write(out);
            }
        }

        List<ExcelRed> redovi = ExcelCitaoc.procitaj(fajl);
        assertEquals(2, redovi.size());
        ExcelRed prvi = redovi.getFirst();
        assertEquals("Genjac", prvi.prezime());
        assertEquals("Ime oca", prvi.imeRoditelja());
        assertEquals("Emir", prvi.ime());
        assertEquals("III", prvi.godinaStudija());
        assertEquals(4, prvi.trajanjeStudija());
        assertEquals(2024, prvi.godinaUpisa());
        assertEquals("19", prvi.soba());
        assertEquals("2691", prvi.brojKartice());
        assertTrue(prvi.ljekarsko());
        assertTrue(prvi.fakultetsko());
        assertEquals(0, new BigDecimal("165.00").compareTo(prvi.uplate().get(10)));
        assertEquals(false, prvi.razduzeniSheet());
        ExcelRed drugi = redovi.get(1);
        assertEquals("Haris", drugi.ime());
        assertEquals(true, drugi.razduzeniSheet());
    }

    @Test
    void numerickaSobaITelefonUNovomRedu() throws Exception {
        Path fajl = folder.resolve("soba-broj.xlsx");
        try (XSSFWorkbook wb = new XSSFWorkbook()) {
            Sheet sheet = wb.createSheet("aktivni");
            Row h = sheet.createRow(0);
            h.createCell(0).setCellValue("Prezime (ime roditelja) ime");
            h.createCell(1).setCellValue("Telefoni roditelja");
            h.createCell(2).setCellValue("Soba");
            Row red = sheet.createRow(1);
            red.createCell(0).setCellValue("Hodžić (Adnan) Amar");
            red.createCell(1).setCellValue("063 233 327\n062 111 222");
            red.createCell(2).setCellValue(9);
            try (var out = Files.newOutputStream(fajl)) {
                wb.write(out);
            }
        }

        ExcelRed red = ExcelCitaoc.procitaj(fajl).getFirst();
        assertEquals("9", red.soba());
        assertEquals(List.of("063 233 327", "062 111 222"), red.telefoniRoditelja());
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
