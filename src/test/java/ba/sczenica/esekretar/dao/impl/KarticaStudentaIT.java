package ba.sczenica.esekretar.dao.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;
import static org.junit.jupiter.api.Assumptions.abort;

import ba.sczenica.esekretar.model.AkademskaGodina;
import ba.sczenica.esekretar.model.KarticaStudenta;
import ba.sczenica.esekretar.model.Prijava;
import ba.sczenica.esekretar.model.Soba;
import ba.sczenica.esekretar.model.Spol;
import ba.sczenica.esekretar.model.StatusPrijave;
import ba.sczenica.esekretar.model.StatusSobe;
import ba.sczenica.esekretar.model.Student;
import ba.sczenica.esekretar.model.TipSobe;
import ba.sczenica.esekretar.service.CijenaService;
import ba.sczenica.esekretar.service.KarticaStudentaService;
import ba.sczenica.esekretar.service.NotifikacijaObjava;
import ba.sczenica.esekretar.service.PostavkeService;
import ba.sczenica.esekretar.service.PrijavaService;
import ba.sczenica.esekretar.service.Session;
import ba.sczenica.esekretar.service.SmjestajService;
import ba.sczenica.esekretar.service.SobaService;
import ba.sczenica.esekretar.service.StudentService;
import ba.sczenica.esekretar.service.UplataService;
import ba.sczenica.esekretar.util.TransactionManager;
import com.itextpdf.kernel.pdf.PdfDocument;
import com.itextpdf.kernel.pdf.PdfName;
import com.itextpdf.kernel.pdf.PdfReader;
import com.itextpdf.kernel.pdf.canvas.parser.PdfTextExtractor;
import com.zaxxer.hikari.HikariDataSource;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Z-04 nad pravim MySQL-om (FR-23): kartica skuplja studenta, fotografiju, prijavu, smještaj i historiju
 * iz baze i snima PDF. Sve je u jednoj transakciji koja se na kraju poništi. Bez baze na 3307 se lokalno
 * preskače, a u CI-ju (DB_URL) mora proći.
 */
class KarticaStudentaIT {

    private static final String DEFAULT_URL =
            "jdbc:mysql://127.0.0.1:3307/esekretar?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Europe/Sarajevo";

    /** Test sprat, kao u ostalim IT testovima; soba na njemu postoji samo unutar transakcije. */
    private static final int SPRAT = 9;

    private static final class Ponisti extends RuntimeException {
    }

    private static final NotifikacijaObjava BEZ_OBAVIJESTI = new NotifikacijaObjava() {
        @Override
        public void objavi(String kljuc, String naslov, String poruka) {
        }

        @Override
        public void ukloni(String kljuc) {
        }
    };

    private static HikariDataSource ds;

    @TempDir Path folder;

    @BeforeAll
    static void baza() {
        String url = env("DB_URL", DEFAULT_URL);
        String user = env("DB_USER", "esekretar");
        String password = env("DB_PASSWORD", "esekretar");
        try (Connection c = DriverManager.getConnection(url, user, password)) {
            c.isValid(3);
        } catch (SQLException e) {
            if (System.getenv("DB_URL") != null) {
                fail("MySQL nije dostupan: " + url);
            }
            abort("MySQL nije dostupan, IT preskočen: " + url);
        }
        ds = new HikariDataSource();
        ds.setJdbcUrl(url);
        ds.setUsername(user);
        ds.setPassword(password);
        ds.setMaximumPoolSize(2);
        Flyway.configure().dataSource(ds).locations("classpath:db/migration").baselineOnMigrate(true).load()
                .migrate();
    }

    @AfterAll
    static void zatvori() {
        if (ds != null) {
            ds.close();
        }
    }

    @Test
    void karticaIzBazeIdeUPdf() {
        TransactionManager tx = new TransactionManager(ds);
        JdbcAkademskaGodinaDao godinaDao = new JdbcAkademskaGodinaDao(tx);
        Path fajl = folder.resolve("kartica.pdf");
        assertThrows(Ponisti.class, () -> tx.inTransaction(() -> {
            AkademskaGodina ag = godinaDao.findAktivna().orElseThrow(() -> new AssertionError("Nema aktivne AG"));
            LocalDate zaduzenje = ag.getDatumOd().plusDays(3);
            LocalDate danas = ag.getDatumOd().plusDays(40);
            Clock sat = Clock.fixed(danas.atTime(10, 0).atZone(ZoneId.systemDefault()).toInstant(),
                    ZoneId.systemDefault());

            JdbcSobaDao sobaDao = new JdbcSobaDao(tx);
            StudentService studentService = new StudentService(new JdbcStudentDao(tx), new JdbcStudentPregledDao(tx),
                    new JdbcFotografijaDao(tx), new JdbcSifarnikDao(tx), tx);
            PrijavaService prijavaService = new PrijavaService(new JdbcPrijavaDao(tx),
                    new JdbcPrijavaStatusHistorijaDao(tx), tx, () -> null);
            SobaService sobaService = new SobaService(sobaDao, tx);
            SmjestajService smjestajService = new SmjestajService(new JdbcSmjestajDao(tx), sobaDao, godinaDao,
                    prijavaService, tx, () -> null);
            UplataService uplataService = new UplataService(new JdbcUplataDao(tx), godinaDao,
                    new CijenaService(new JdbcCijenaSmjestajaDao(tx), godinaDao, () -> null, sat), prijavaService,
                    tx, () -> null, BEZ_OBAVIJESTI, sat);
            PostavkeService postavke = new PostavkeService(new JdbcPostavkeDao(tx), new JdbcKorisnikDao(tx),
                    new Session());
            KarticaStudentaService kartice = new KarticaStudentaService(studentService, prijavaService,
                    smjestajService, sobaService, uplataService, godinaDao, postavke, sat);

            long soba = sobaDao.insert(new Soba(null, "IT70", SPRAT, 2, TipSobe.ZENSKA, StatusSobe.AKTIVNA, null));
            Student s = new Student();
            s.setPrezime("Itkartica");
            s.setIme("Đana");
            s.setImeRoditelja("Šefik");
            s.setSpol(Spol.Z);
            s.setJmbg("9900007000003");
            s.setOpcina("Žepče");
            long studentId = studentService.kreiraj(s);
            studentService.snimiFotografiju(studentId, SLIKA);

            Prijava p = new Prijava();
            p.setStudentId(studentId);
            p.setAkademskaGodinaId(ag.getId());
            p.setFakultet("Ekonomski fakultet");
            p.setGodinaStudijaCiklus("III / I");
            p.setDatumPrijave(ag.getDatumOd().minusDays(20));
            p.setBrojUgovora("IT-UG-7");
            p.setLjekarskoUvjerenje(true);
            p.setFakultetskoUvjerenje(true);
            long prijavaId = prijavaService.kreiraj(p);
            smjestajService.zaduzi(prijavaId, soba, zaduzenje, "IT-K-70", null);

            KarticaStudenta k = kartice.pripremi(studentId);
            assertEquals("Itkartica (Šefik) Đana", k.student().getPunoIme());
            assertNotNull(k.fotografija(), "Fotografija iz baze");
            assertEquals(ag.getNaziv(), k.nazivGodine());
            assertEquals(StatusPrijave.PRIMLJEN, k.prijava().getStatus(), "Zaduženje prima prijavu");
            assertEquals("IT-K-70", k.prijava().getBrojKartice());
            assertEquals(1, k.smjestaj().size());
            assertEquals(new KarticaStudenta.RedSmjestaja("IT70", zaduzenje, null, null), k.smjestaj().get(0));
            assertTrue(k.historija().stream().anyMatch(h -> h.getNoviStatus() == StatusPrijave.PRIMLJEN));

            kartice.izvezi(k, fajl);
            throw new Ponisti();
        }));

        try (PdfDocument pdf = new PdfDocument(new PdfReader(fajl.toFile()))) {
            String t = PdfTextExtractor.getTextFromPage(pdf.getPage(1));
            assertTrue(t.contains("Itkartica (Šefik) Đana"), t);
            assertTrue(t.contains("Ekonomski fakultet") && t.contains("IT-UG-7") && t.contains("IT70"), t);
            assertTrue(t.contains("primljen"), t);
            assertTrue(!pdf.getPage(1).getResources().getResourceNames(PdfName.XObject).isEmpty(), "Fotografija");
        } catch (java.io.IOException e) {
            throw new AssertionError(e);
        }
        assertTrue(Files.exists(fajl));
    }

    /** Najmanji ispravan PNG (1×1); StudentService ga spremi kao JPEG. */
    private static final byte[] SLIKA = java.util.Base64.getDecoder().decode(
            "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mP8z8BQDwAEhQGAhKmMIQAAAABJRU5ErkJggg==");

    private static String env(String name, String fallback) {
        String v = System.getenv(name);
        return v == null || v.isBlank() ? fallback : v;
    }
}
