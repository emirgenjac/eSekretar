package ba.sczenica.esekretar.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import ba.sczenica.esekretar.dao.AkademskaGodinaDao;
import ba.sczenica.esekretar.dao.IzvjestajDao;
import ba.sczenica.esekretar.model.AkademskaGodina;
import ba.sczenica.esekretar.model.IzvjestajRed;
import ba.sczenica.esekretar.model.ObuhvatIzvjestaja;
import ba.sczenica.esekretar.model.Spol;
import ba.sczenica.esekretar.model.StanjeSmjestaja;
import ba.sczenica.esekretar.model.StatusPrijave;
import ba.sczenica.esekretar.model.VrstaIzvjestaja;
import ba.sczenica.esekretar.report.FormatIzvoza;
import ba.sczenica.esekretar.report.TableData;
import com.itextpdf.kernel.pdf.PdfDocument;
import com.itextpdf.kernel.pdf.PdfReader;
import com.itextpdf.kernel.pdf.canvas.parser.PdfTextExtractor;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.usermodel.XSSFSheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Spisak za ministarstvo mora izgledati kao primjer iz D-07 (docs/izvjestaji/ministarstvo-primjer.xlsx i .pdf,
 * TC-FR15-02, -03, -04, -10, -12). Podaci se čitaju iz samog primjera (61 student, stanje 18.11.2026.), prolaze
 * kroz IzvjestajService i izvoze, pa se rezultat poredi s primjerom ćeliju po ćeliju.
 */
class IzvjestajMinistarstvoTest {

    static final Path PRIMJER_XLSX = Path.of("docs/izvjestaji/ministarstvo-primjer.xlsx");
    static final LocalDate DAN = LocalDate.of(2026, 11, 18);
    static final long AG_ID = 5L;

    @TempDir
    Path folder;

    IzvjestajService servis;
    List<IzvjestajRed> redovi;

    @BeforeEach
    void setUp() throws Exception {
        redovi = redoviIzPrimjera();
        IzvjestajDao dao = mock(IzvjestajDao.class);
        // Dodatno: strani i razduženi ne smiju ući u spisak "Smješteni (aktivni)".
        List<IzvjestajRed> sviRedovi = new ArrayList<>(redovi);
        sviRedovi.add(red(900L, "Strani", "Student", null, null, null, true, StanjeSmjestaja.AKTIVAN));
        sviRedovi.add(red(901L, "Razduženi", "Student", "0101004170001", "09-1/26", "Zenica", false,
                StanjeSmjestaja.RAZDUZEN));
        sviRedovi.add(red(902L, "Čekanje", "Student", "0101004170002", null, "Zenica", false,
                StanjeSmjestaja.BEZ_SMJESTAJA));
        when(dao.findByGodina(AG_ID)).thenReturn(sviRedovi);

        AkademskaGodinaDao godine = mock(AkademskaGodinaDao.class);
        AkademskaGodina ag = new AkademskaGodina("2026/2027", LocalDate.of(2026, 10, 1), LocalDate.of(2027, 7, 15));
        ag.setId(AG_ID);
        when(godine.findById(AG_ID)).thenReturn(Optional.of(ag));

        PostavkeService postavke = mock(PostavkeService.class);
        when(postavke.ucitaj()).thenReturn(new PostavkeService.PostavkeEkran("JU Studentski centar Zenica",
                "Crkvice 50, Zenica", null, null, 0, 0));

        servis = new IzvjestajService(dao, godine, mock(SobaService.class), mock(UplataService.class), postavke,
                Clock.fixed(DAN.atStartOfDay(ZoneId.systemDefault()).toInstant(), ZoneId.systemDefault()));
    }

    /** TC-FR15-02, -03, -12: isti sadržaj, formati ćelija, zaglavlje, potpisi i podešen ispis kao primjer. */
    @Test
    void excelJeKaoPrimjer() throws Exception {
        TableData podaci = servis.generisi(VrstaIzvjestaja.MINISTARSTVO, AG_ID, ObuhvatIzvjestaja.AKTIVNI);
        Path fajl = folder.resolve(FormatIzvoza.XLSX.saEkstenzijom(podaci.nazivFajla()));
        servis.izvezi(podaci, FormatIzvoza.XLSX, fajl);

        try (XSSFWorkbook primjer = new XSSFWorkbook(Files.newInputStream(PRIMJER_XLSX));
             XSSFWorkbook nas = new XSSFWorkbook(Files.newInputStream(fajl))) {
            XSSFSheet p = primjer.getSheetAt(0);
            XSSFSheet n = nas.getSheetAt(0);
            assertEquals(1, nas.getNumberOfSheets());
            assertEquals("Ministarstvo", n.getSheetName());
            assertEquals(p.getLastRowNum(), n.getLastRowNum());
            DataFormatter f = new DataFormatter();
            for (int r = 0; r <= p.getLastRowNum(); r++) {
                for (int c = 0; c < 12; c++) {
                    Cell cp = celija(p, r, c);
                    Cell cn = celija(n, r, c);
                    String adresa = new CellRangeAddress(r, r, c, c).formatAsString();
                    assertEquals(tekst(f, cp), tekst(f, cn), "Ćelija " + adresa);
                    if (cp != null && cp.getCellType() != CellType.BLANK) {
                        assertEquals(cp.getCellType(), cn.getCellType(), "Tip ćelije " + adresa);
                        assertEquals(cp.getCellStyle().getDataFormatString(), cn.getCellStyle().getDataFormatString(),
                                "Format ćelije " + adresa);
                        assertEquals(cp.getCellStyle().getAlignment(), cn.getCellStyle().getAlignment(),
                                "Poravnanje " + adresa);
                    }
                }
            }
            // JMBG s vodećom nulom ostaje tekst (TC-FR15-03).
            Cell jmbg = n.getRow(7 + indeksJmbg("0911003194321")).getCell(11);
            assertEquals(CellType.STRING, jmbg.getCellType());
            assertEquals("@", jmbg.getCellStyle().getDataFormatString());

            assertEquals(List.of("A4:L4", "A5:L5"), n.getMergedRegions().stream()
                    .map(CellRangeAddress::formatAsString).sorted().toList());
            assertEquals(p.getPaneInformation().getHorizontalSplitPosition(),
                    n.getPaneInformation().getHorizontalSplitPosition());
            assertEquals(p.getCTWorksheet().getAutoFilter().getRef(), n.getCTWorksheet().getAutoFilter().getRef());
            assertEquals("$7:$7", n.getRepeatingRows().formatAsString().replace("7:7", "$7:$7").replace("$$", "$"));
            assertTrue(n.getPrintSetup().getLandscape());
            assertEquals(1, n.getPrintSetup().getFitWidth());
            assertEquals(0, n.getPrintSetup().getFitHeight());
            assertTrue(n.getFitToPage());
            assertEquals(p.getFooter().getLeft(), n.getFooter().getLeft());
            assertEquals(p.getFooter().getRight(), n.getFooter().getRight());
            for (int c = 0; c < 12; c++) {
                assertEquals(p.getColumnWidth(c), n.getColumnWidth(c), "Širina kolone " + c);
            }
            assertEquals("eSekretar", nas.getProperties().getCoreProperties().getCreator());
            assertEquals("Spisak za ministarstvo AG 2026/2027", nas.getProperties().getCoreProperties().getTitle());
        }
    }

    /** TC-FR15-04: naša slova, zaglavlje tabele na svakoj strani, "Strana X od Y", potpisi, metapodaci. */
    @Test
    void pdfImaNaslovZaglavljeNaSvakojStraniIStrane() throws Exception {
        TableData podaci = servis.generisi(VrstaIzvjestaja.MINISTARSTVO, AG_ID, ObuhvatIzvjestaja.AKTIVNI);
        Path fajl = folder.resolve("Ministarstvo.pdf");
        servis.izvezi(podaci, FormatIzvoza.PDF, fajl);

        try (PdfDocument pdf = new PdfDocument(new PdfReader(fajl.toFile()))) {
            int strana = pdf.getNumberOfPages();
            assertTrue(strana >= 2, "61 student ide na više strana");
            assertEquals("Spisak za ministarstvo AG 2026/2027", pdf.getDocumentInfo().getTitle());
            StringBuilder sve = new StringBuilder();
            for (int i = 1; i <= strana; i++) {
                String t = PdfTextExtractor.getTextFromPage(pdf.getPage(i));
                assertTrue(t.contains("JMBG"), "Zaglavlje tabele na strani " + i);
                assertTrue(t.contains("Strana " + i + " od " + strana), "Broj strane " + i);
                assertTrue(t.contains("eSekretar · Spisak za ministarstvo · AG 2026/2027"));
                sve.append(t).append('\n');
            }
            String prva = PdfTextExtractor.getTextFromPage(pdf.getPage(1));
            assertTrue(prva.contains("SPISAK STUDENATA SMJEŠTENIH U STUDENTSKOM DOMU"));
            assertTrue(prva.contains("Akademska 2026/2027. godina · stanje na dan 18.11.2026."));
            assertTrue(prva.contains("JU Studentski centar Zenica"));
            assertTrue(prva.contains("Broj:"));
            String zadnja = PdfTextExtractor.getTextFromPage(pdf.getPage(strana));
            assertTrue(zadnja.contains("Ukupno studenata: 61"));
            assertTrue(zadnja.contains("Zenica, 18.11.2026."));
            assertTrue(zadnja.contains("Sačinio/la:") && zadnja.contains("Direktor:") && zadnja.contains("M.P."));
            assertTrue(sve.toString().contains("Šabanović") && sve.toString().contains("Ćatić")
                    && sve.toString().contains("Đulić"), "Naša slova");
            assertFalse(sve.toString().contains("Strani") || sve.toString().contains("Razduženi"));
            // Prvi i posljednji student su redom kao u primjeru.
            assertTrue(sve.indexOf("Ahmetović") < sve.indexOf("Žilić"));
            assertNotNull(pdf.getPage(1).getResources().getResource(com.itextpdf.kernel.pdf.PdfName.Font));
        }
    }

    /** TC-FR15-10: predloženi naziv fajla. */
    @Test
    void predlozeniNazivFajla() {
        assertEquals("Ministarstvo_2026-2027_2026-11-18",
                servis.generisi(VrstaIzvjestaja.MINISTARSTVO, AG_ID, ObuhvatIzvjestaja.AKTIVNI).nazivFajla());
        assertEquals("Ministarstvo_2026-2027_svi_2026-11-18",
                servis.generisi(VrstaIzvjestaja.MINISTARSTVO, AG_ID, ObuhvatIzvjestaja.SVI).nazivFajla());
        assertEquals("Ministarstvo_2026-2027_2026-11-18.xlsx", FormatIzvoza.XLSX.saEkstenzijom(
                "Ministarstvo_2026-2027_2026-11-18"));
        assertEquals("spisak.PDF", FormatIzvoza.PDF.saEkstenzijom("spisak.PDF"));
    }

    /** TC-FR15-05: razduženi samo u "Svi smješteni u AG"; strani i bez smještaja ni u jednom. */
    @Test
    void obuhvat() {
        TableData aktivni = servis.generisi(VrstaIzvjestaja.MINISTARSTVO, AG_ID, ObuhvatIzvjestaja.AKTIVNI);
        TableData svi = servis.generisi(VrstaIzvjestaja.MINISTARSTVO, AG_ID, ObuhvatIzvjestaja.SVI);
        assertEquals(61, aktivni.redovi().size());
        assertEquals(62, svi.redovi().size());
        assertTrue(svi.redovi().stream().anyMatch(r -> "Razduženi".equals(r.celija(2))));
        assertFalse(svi.redovi().stream().anyMatch(r -> "Strani".equals(r.celija(2)) || "Čekanje".equals(r.celija(2))));
        assertEquals("Akademska 2026/2027. godina · svi smješteni u toku godine", svi.podnaslov());
        assertEquals("Ukupno studenata: 62", svi.ukupno());
    }

    private int indeksJmbg(String jmbg) {
        for (int i = 0; i < redovi.size(); i++) {
            if (jmbg.equals(redovi.get(i).jmbg())) {
                return i;
            }
        }
        throw new AssertionError("Nema JMBG " + jmbg + " u primjeru");
    }

    private static Cell celija(XSSFSheet s, int r, int c) {
        Row row = s.getRow(r);
        return row == null ? null : row.getCell(c);
    }

    private static String tekst(DataFormatter f, Cell c) {
        return c == null ? "" : f.formatCellValue(c);
    }

    /** Redovi 8..68 primjera kao da dolaze iz baze. */
    static List<IzvjestajRed> redoviIzPrimjera() throws Exception {
        List<IzvjestajRed> lista = new ArrayList<>();
        try (InputStream in = Files.newInputStream(PRIMJER_XLSX); XSSFWorkbook wb = new XSSFWorkbook(in)) {
            XSSFSheet s = wb.getSheetAt(0);
            DataFormatter f = new DataFormatter();
            for (int r = 7; r < s.getLastRowNum(); r++) {
                Row row = s.getRow(r);
                if (row == null || row.getCell(0) == null || row.getCell(0).getCellType() != CellType.NUMERIC) {
                    break;
                }
                long id = r;
                lista.add(new IzvjestajRed(id, id, StatusPrijave.PRIMLJEN, StanjeSmjestaja.AKTIVAN,
                        f.formatCellValue(row.getCell(1)), f.formatCellValue(row.getCell(2)),
                        f.formatCellValue(row.getCell(3)), "ZDK", "Zeničko-dobojski", f.formatCellValue(row.getCell(4)),
                        f.formatCellValue(row.getCell(5)), Spol.M, f.formatCellValue(row.getCell(11)), false, null, null,
                        f.formatCellValue(row.getCell(10)), f.formatCellValue(row.getCell(6)),
                        f.formatCellValue(row.getCell(7)), (int) row.getCell(8).getNumericCellValue(),
                        (int) row.getCell(9).getNumericCellValue(), DAN, null, null, "101", 1, DAN, null));
            }
        }
        assertEquals(61, lista.size());
        return lista;
    }

    static IzvjestajRed red(long id, String prezime, String ime, String jmbg, String ugovor, String opcina,
                            boolean strani, StanjeSmjestaja stanje) {
        return new IzvjestajRed(id, id, StatusPrijave.PRIMLJEN, stanje, ime, prezime, "Otac", "ZDK", "Zeničko-dobojski",
                opcina, null, Spol.M, jmbg, strani, strani ? "Turska" : null, strani ? "U1234567" : null, ugovor,
                "Politehnički fakultet", "I", 4, 2026, DAN, null, null, "101", 1, DAN,
                stanje == StanjeSmjestaja.RAZDUZEN ? DAN : null);
    }
}
