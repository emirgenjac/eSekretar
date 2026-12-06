package ba.sczenica.esekretar.service;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ba.sczenica.esekretar.dao.AkademskaGodinaDao;
import ba.sczenica.esekretar.model.AkademskaGodina;
import ba.sczenica.esekretar.model.Kanton;
import ba.sczenica.esekretar.model.KarticaStudenta;
import ba.sczenica.esekretar.model.KarticaUplata;
import ba.sczenica.esekretar.model.MjesecUplate;
import ba.sczenica.esekretar.model.Prijava;
import ba.sczenica.esekretar.model.PrijavaStatusHistorija;
import ba.sczenica.esekretar.model.RazlogRazduzenja;
import ba.sczenica.esekretar.model.Smjestaj;
import ba.sczenica.esekretar.model.Soba;
import ba.sczenica.esekretar.model.Spol;
import ba.sczenica.esekretar.model.StanjeMjeseca;
import ba.sczenica.esekretar.model.StatusPrijave;
import ba.sczenica.esekretar.model.StatusSobe;
import ba.sczenica.esekretar.model.Student;
import ba.sczenica.esekretar.model.TelefonRoditelja;
import ba.sczenica.esekretar.model.TipSobe;
import ba.sczenica.esekretar.model.Uplata;
import ba.sczenica.esekretar.report.IzvozException;
import com.itextpdf.kernel.pdf.PdfDocument;
import com.itextpdf.kernel.pdf.PdfName;
import com.itextpdf.kernel.pdf.PdfReader;
import com.itextpdf.kernel.pdf.canvas.parser.PdfTextExtractor;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

/** Z-04 (FR-23): podaci PDF kartice studenta i sam PDF (tekst, fotografija, podnožje). */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class KarticaStudentaServiceTest {

    static final long STUDENT = 7L;
    static final long AG = 3L;
    static final long PRIJAVA = 40L;
    static final LocalDate DANAS = LocalDate.of(2026, 12, 6);
    static final ZoneId ZONA = ZoneId.of("Europe/Sarajevo");
    static final BigDecimal CIJENA = new BigDecimal("165.00");

    @Mock StudentService studentService;
    @Mock PrijavaService prijavaService;
    @Mock SmjestajService smjestajService;
    @Mock SobaService sobaService;
    @Mock UplataService uplataService;
    @Mock AkademskaGodinaDao godinaDao;
    @Mock PostavkeService postavkeService;

    @TempDir Path folder;

    Student student;
    Prijava prijava;
    KarticaStudentaService servis;

    @BeforeEach
    void setUp() {
        student = new Student();
        student.setId(STUDENT);
        student.setPrezime("Šabanović");
        student.setImeRoditelja("Ćazim");
        student.setIme("Đulsa");
        student.setSpol(Spol.Z);
        student.setJmbg("0101005185001");
        student.setBrojLicne("1E2F3G4H5");
        student.setAdresa("Maršala Tita 12");
        student.setOpcina("Žepče");
        student.setKantonId(4L);
        student.setTelefon("061 111 222");
        student.setEmail("dulsa@primjer.ba");
        student.setTelefoniRoditelja(List.of(new TelefonRoditelja("majka", "062 333 444")));
        when(studentService.getStudent(STUDENT)).thenReturn(student);
        Kanton zdk = new Kanton();
        zdk.setId(4L);
        zdk.setNaziv("Zeničko-dobojski");
        when(studentService.getKantoni()).thenReturn(List.of(zdk));
        when(studentService.getFotografija(STUDENT)).thenReturn(Optional.empty());

        when(postavkeService.ucitaj()).thenReturn(new PostavkeService.PostavkeEkran(
                "JU Studentski centar Zenica", "Crkvice 4, Zenica", null, null, 0, 0));

        AkademskaGodina ag = new AkademskaGodina("2026/2027", LocalDate.of(2026, 10, 1), LocalDate.of(2027, 7, 15));
        ag.setId(AG);
        ag.setAktivna(true);
        when(godinaDao.findAktivna()).thenReturn(Optional.of(ag));

        prijava = new Prijava();
        prijava.setId(PRIJAVA);
        prijava.setStudentId(STUDENT);
        prijava.setAkademskaGodinaId(AG);
        prijava.setStatus(StatusPrijave.PRIMLJEN);
        prijava.setFakultet("Politehnički fakultet");
        prijava.setGodinaStudijaCiklus("II / I");
        prijava.setDatumPrijave(LocalDate.of(2026, 9, 10));
        prijava.setBrojUgovora("U-17/26");
        prijava.setBrojKartice("K-0042");
        prijava.setLjekarskoUvjerenje(true);
        when(prijavaService.getPrijava(STUDENT, AG)).thenReturn(Optional.of(prijava));

        Smjestaj prvi = new Smjestaj(PRIJAVA, 1L, LocalDate.of(2026, 10, 1), null, 1L);
        prvi.setDatumRazduzenja(LocalDate.of(2026, 11, 3));
        prvi.setRazlogRazduzenja(RazlogRazduzenja.PREMJESTAJ);
        Smjestaj drugi = new Smjestaj(PRIJAVA, 2L, LocalDate.of(2026, 11, 3), null, 1L);
        when(smjestajService.getHistorija(PRIJAVA)).thenReturn(List.of(prvi, drugi));
        when(sobaService.getSoba(1L)).thenReturn(Optional.of(soba(1L, "105")));
        when(sobaService.getSoba(2L)).thenReturn(Optional.of(soba(2L, "212")));

        PrijavaStatusHistorija h = new PrijavaStatusHistorija(PRIJAVA, StatusPrijave.PRIJAVLJEN,
                StatusPrijave.PRIMLJEN, "zadužena soba 105", 1L);
        h.setKreirano(LocalDateTime.of(2026, 10, 1, 9, 15));
        when(prijavaService.getHistorija(PRIJAVA)).thenReturn(List.of(h));

        when(uplataService.getKarticaAkoImaSmjestaj(PRIJAVA)).thenReturn(Optional.of(uplate()));

        Clock sat = Clock.fixed(DANAS.atTime(9, 0).atZone(ZONA).toInstant(), ZONA);
        servis = new KarticaStudentaService(studentService, prijavaService, smjestajService, sobaService,
                uplataService, godinaDao, postavkeService, sat);
    }

    @Test
    void pripremaSkupljaPodatkeAktivneGodine() {
        KarticaStudenta k = servis.pripremi(STUDENT);

        assertEquals("JU Studentski centar Zenica", k.ustanova());
        assertEquals("Crkvice 4, Zenica", k.adresaUstanove());
        assertEquals(DANAS, k.datum());
        assertEquals("Zeničko-dobojski", k.kanton());
        assertEquals("2026/2027", k.nazivGodine());
        assertEquals(PRIJAVA, k.prijava().getId());
        assertEquals(List.of(
                new KarticaStudenta.RedSmjestaja("105", LocalDate.of(2026, 10, 1), LocalDate.of(2026, 11, 3),
                        "premješten"),
                new KarticaStudenta.RedSmjestaja("212", LocalDate.of(2026, 11, 3), null, null)), k.smjestaj());
        assertEquals(1, k.historija().size());
        assertEquals(CIJENA, k.uplate().cijena());
        assertNull(k.fotografija());
    }

    @Test
    void bezAktivneGodineSamoLicniPodaci() {
        when(godinaDao.findAktivna()).thenReturn(Optional.empty());

        KarticaStudenta k = servis.pripremi(STUDENT);

        assertNull(k.nazivGodine());
        assertNull(k.prijava());
        assertTrue(k.smjestaj().isEmpty());
        assertNull(k.uplate());
        verify(prijavaService, never()).getPrijava(anyLong(), anyLong());
    }

    @Test
    void bezPrijaveNemaSmjestajaNiUplata() {
        when(prijavaService.getPrijava(STUDENT, AG)).thenReturn(Optional.empty());

        KarticaStudenta k = servis.pripremi(STUDENT);

        assertEquals("2026/2027", k.nazivGodine());
        assertNull(k.prijava());
        assertTrue(k.historija().isEmpty());
        verify(smjestajService, never()).getHistorija(anyLong());
        verify(uplataService, never()).getKarticaAkoImaSmjestaj(anyLong());
    }

    @Test
    void godinaBezCijeneDajeKarticuBezUplata() {
        when(uplataService.getKarticaAkoImaSmjestaj(PRIJAVA))
                .thenThrow(new PoslovnoPraviloException("Za AG 2026/2027 nije unesena cijena smještaja."));

        KarticaStudenta k = servis.pripremi(STUDENT);

        assertNull(k.uplate());
        assertEquals(2, k.smjestaj().size());
    }

    @Test
    void fotografijaIdeNaKarticu() throws Exception {
        byte[] jpeg = jpeg();
        when(studentService.getFotografija(STUDENT)).thenReturn(Optional.of(jpeg));

        KarticaStudenta k = servis.pripremi(STUDENT);
        assertArrayEquals(jpeg, k.fotografija());

        Path fajl = folder.resolve("kartica.pdf");
        servis.izvezi(k, fajl);
        try (PdfDocument pdf = new PdfDocument(new PdfReader(fajl.toFile()))) {
            assertFalse(pdf.getPage(1).getResources().getResourceNames(PdfName.XObject).isEmpty(),
                    "Fotografija je slika na prvoj strani");
            assertFalse(PdfTextExtractor.getTextFromPage(pdf.getPage(1)).contains("bez fotografije"));
        }
    }

    @Test
    void pdfImaSveSekcije() throws Exception {
        Path fajl = folder.resolve("kartica.pdf");
        servis.izvezi(servis.pripremi(STUDENT), fajl);

        try (PdfDocument pdf = new PdfDocument(new PdfReader(fajl.toFile()))) {
            assertEquals(1, pdf.getNumberOfPages());
            assertEquals("Kartica studenta: Šabanović (Ćazim) Đulsa", pdf.getDocumentInfo().getTitle());
            String t = PdfTextExtractor.getTextFromPage(pdf.getPage(1));
            for (String ocekivano : List.of(
                    "JU Studentski centar Zenica", "Crkvice 4, Zenica", "Datum: 06.12.2026.",
                    "KARTICA STUDENTA", "Akademska godina 2026/2027",
                    "Šabanović (Ćazim) Đulsa", "ženski", "0101005185001", "Žepče", "Zeničko-dobojski",
                    "majka: 062 333 444", "bez fotografije",
                    "PRIJAVA ZA AG 2026/2027", "primljen", "Politehnički fakultet", "U-17/26", "K-0042",
                    "SMJEŠTAJ", "105", "212", "u sobi", "premješten",
                    "UPLATE", "Cijena smještaja: 165,00 KM mjesečno", "X", "XI", "P-118",
                    "Dug na 06.12.2026.: 165,00 KM (neplaćeno: XII)",
                    "HISTORIJA STATUSA", "prijavljen → primljen", "01.10.2026. 09:15",
                    "eSekretar · Kartica studenta: Šabanović (Ćazim) Đulsa", "Strana 1 od 1")) {
                assertTrue(t.contains(ocekivano), "Na kartici fali: " + ocekivano + "\n---\n" + t);
            }
            assertFalse(t.contains("STRANI STUDENT"));
        }
    }

    @Test
    void straniStudentImaSvojuSekciju() throws Exception {
        student.setStrani(true);
        student.setJmbg(null);
        student.setDrzava("Turska");
        student.setBrojPasosa("U12345678");
        student.setProgramRazmjene("Erasmus+");
        student.setBoravakOd(LocalDate.of(2026, 10, 1));
        student.setBoravakDo(LocalDate.of(2027, 2, 28));
        when(godinaDao.findAktivna()).thenReturn(Optional.empty());

        Path fajl = folder.resolve("strani.pdf");
        servis.izvezi(servis.pripremi(STUDENT), fajl);

        try (PdfDocument pdf = new PdfDocument(new PdfReader(fajl.toFile()))) {
            String t = PdfTextExtractor.getTextFromPage(pdf.getPage(1));
            assertTrue(t.contains("STRANI STUDENT"));
            assertTrue(t.contains("Turska") && t.contains("U12345678") && t.contains("Erasmus+"));
            assertTrue(t.contains("01.10.2026. – 28.02.2027."));
            assertFalse(t.contains("JMBG"), "Strani student bez JMBG nema taj red");
            assertTrue(t.contains("Nije postavljena aktivna akademska godina."));
            assertFalse(t.contains("SMJEŠTAJ"));
        }
    }

    @Test
    void dugaHistorijaIdeNaViseStrana() throws Exception {
        List<PrijavaStatusHistorija> historija = new ArrayList<>();
        for (int i = 0; i < 60; i++) {
            PrijavaStatusHistorija h = new PrijavaStatusHistorija(PRIJAVA, StatusPrijave.LISTA_CEKANJA,
                    StatusPrijave.PRIJAVLJEN, "promjena " + i, 1L);
            h.setKreirano(LocalDateTime.of(2026, 9, 1, 8, 0).plusDays(i));
            historija.add(h);
        }
        when(prijavaService.getHistorija(PRIJAVA)).thenReturn(historija);

        Path fajl = folder.resolve("duga.pdf");
        servis.izvezi(servis.pripremi(STUDENT), fajl);

        try (PdfDocument pdf = new PdfDocument(new PdfReader(fajl.toFile()))) {
            int strana = pdf.getNumberOfPages();
            assertTrue(strana >= 2);
            for (int i = 1; i <= strana; i++) {
                String t = PdfTextExtractor.getTextFromPage(pdf.getPage(i));
                assertTrue(t.contains("Strana " + i + " od " + strana), "Podnožje na strani " + i);
                assertTrue(t.contains("eSekretar · Kartica studenta: Šabanović (Ćazim) Đulsa"));
            }
            String zadnja = PdfTextExtractor.getTextFromPage(pdf.getPage(strana));
            assertTrue(zadnja.contains("Datum") && zadnja.contains("Promjena"),
                    "Zaglavlje tabele se ponavlja na novoj strani");
        }
    }

    @Test
    void otvorenFajlDajePorukuZaKorisnika() throws Exception {
        Path fajl = folder.resolve("kartica.pdf");
        Files.createDirectory(fajl);
        Files.writeString(fajl.resolve("unutra.txt"), "x");

        IzvozException e = assertThrows(IzvozException.class, () -> servis.izvezi(servis.pripremi(STUDENT), fajl));
        assertTrue(e.getMessage().startsWith("Fajl je otvoren") || e.getMessage().startsWith("Fajl se ne može"),
                e.getMessage());
        assertTrue(Files.isDirectory(fajl), "Postojeći sadržaj ostaje");
    }

    @Test
    void nazivFajlaBezZabranjenihZnakova() {
        Student s = new Student();
        s.setPrezime("Ćatić Hodžić");
        s.setIme("Ana/Marija?");
        assertEquals("Kartica_Ćatić_Hodžić_AnaMarija_2026-12-06", KarticaStudentaService.nazivFajla(s, DANAS));
    }

    // --- pomoćno ---

    private static Soba soba(Long id, String broj) {
        return new Soba(id, broj, 1, 2, TipSobe.ZENSKA, StatusSobe.AKTIVNA, null);
    }

    /** X i XI plaćeni, XII nije; ostatak AG još nije dospio. */
    private static KarticaUplata uplate() {
        Uplata okt = new Uplata(PRIJAVA, 10, CIJENA, LocalDate.of(2026, 10, 5));
        okt.setBrojPriznanice("P-101");
        Uplata nov = new Uplata(PRIJAVA, 11, CIJENA, LocalDate.of(2026, 11, 4));
        nov.setBrojPriznanice("P-118");
        List<MjesecUplate> mjeseci = List.of(
                new MjesecUplate(YearMonth.of(2026, 10), StanjeMjeseca.PLACENO, CIJENA, okt),
                new MjesecUplate(YearMonth.of(2026, 11), StanjeMjeseca.PLACENO, CIJENA, nov),
                new MjesecUplate(YearMonth.of(2026, 12), StanjeMjeseca.NEPLACENO, CIJENA, null),
                new MjesecUplate(YearMonth.of(2027, 1), StanjeMjeseca.NIJE_DOSPJELO, CIJENA, null));
        BigDecimal obaveza = CIJENA.multiply(BigDecimal.valueOf(3));
        BigDecimal uplaceno = CIJENA.multiply(BigDecimal.valueOf(2));
        return new KarticaUplata(PRIJAVA, "Šabanović (Ćazim) Đulsa", "212", true, LocalDate.of(2026, 10, 1), null,
                CIJENA, mjeseci, obaveza, uplaceno, CIJENA, CIJENA, DANAS);
    }

    private static byte[] jpeg() throws Exception {
        BufferedImage slika = new BufferedImage(600, 800, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = slika.createGraphics();
        g.setColor(new Color(0x33, 0x66, 0x99));
        g.fillRect(0, 0, 600, 800);
        g.dispose();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(slika, "jpg", out);
        return out.toByteArray();
    }
}
