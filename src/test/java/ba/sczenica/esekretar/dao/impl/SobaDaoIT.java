package ba.sczenica.esekretar.dao.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;
import static org.junit.jupiter.api.Assumptions.abort;

import ba.sczenica.esekretar.model.PopunjenostSobe;
import ba.sczenica.esekretar.model.Prijava;
import ba.sczenica.esekretar.model.RazlogRazduzenja;
import ba.sczenica.esekretar.model.Smjestaj;
import ba.sczenica.esekretar.model.Soba;
import ba.sczenica.esekretar.model.Spol;
import ba.sczenica.esekretar.model.StanarSobe;
import ba.sczenica.esekretar.model.StatusSobe;
import ba.sczenica.esekretar.model.Student;
import ba.sczenica.esekretar.model.TelefonRoditelja;
import ba.sczenica.esekretar.model.TipSobe;
import ba.sczenica.esekretar.service.PrijavaService;
import ba.sczenica.esekretar.service.StudentService;
import ba.sczenica.esekretar.util.TransactionManager;
import com.zaxxer.hikari.HikariDataSource;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * N-02 nad pravim MySQL-om: JdbcSobaDao (CRUD, ograničenja iz šeme, pregled po spratu, popunjenost,
 * stanari i historija, zaključavanje). Svaki test radi u transakciji koja se na kraju poništi, pa
 * razvojna baza ostaje kakva je bila. Test sobe su na spratu 9, na kojem seed nema soba. CI postavlja
 * DB_URL i tada je pad obavezan; lokalno, bez Docker baze na 3307, test se preskače.
 */
class SobaDaoIT {

    private static final String DEFAULT_URL =
            "jdbc:mysql://127.0.0.1:3307/esekretar?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Europe/Sarajevo";

    private static final int SPRAT = 9;

    /** Baca se na kraju testa da TransactionManager uradi rollback. */
    private static final class Ponisti extends RuntimeException {
    }

    private static HikariDataSource ds;

    private TransactionManager tx;
    private JdbcSobaDao sobaDao;
    private JdbcSmjestajDao smjestajDao;
    private JdbcAkademskaGodinaDao godinaDao;
    private StudentService studentService;
    private PrijavaService prijavaService;
    private long agId;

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

    @BeforeEach
    void setUp() {
        tx = new TransactionManager(ds);
        sobaDao = new JdbcSobaDao(tx);
        smjestajDao = new JdbcSmjestajDao(tx);
        godinaDao = new JdbcAkademskaGodinaDao(tx);
        studentService = new StudentService(new JdbcStudentDao(tx), new JdbcStudentPregledDao(tx),
                new JdbcFotografijaDao(tx), new JdbcSifarnikDao(tx), tx);
        prijavaService = new PrijavaService(new JdbcPrijavaDao(tx), new JdbcPrijavaStatusHistorijaDao(tx), tx,
                () -> null);
    }

    /** Izvrši test u transakciji i poništi sve što je upisao. */
    private void uTransakciji(Runnable test) {
        assertThrows(Ponisti.class, () -> tx.inTransaction(() -> {
            agId = godinaDao.findAll().stream().filter(g -> g.getNaziv().equals("2026/2027")).findFirst()
                    .orElseThrow().getId();
            test.run();
            throw new Ponisti();
        }));
    }

    private long soba(String broj, int kapacitet, TipSobe tip) {
        return sobaDao.insert(new Soba(null, broj, SPRAT, kapacitet, tip, StatusSobe.AKTIVNA, null));
    }

    private long prijava(String jmbg, String prezime, Spol spol) {
        Student s = new Student();
        s.setPrezime(prezime);
        s.setIme("Test");
        s.setImeRoditelja("Roditelj");
        s.setSpol(spol);
        s.setJmbg(jmbg);
        s.setOpcina("Visoko");
        s.setTelefoniRoditelja(List.of(new TelefonRoditelja("otac", "061 111 222")));
        long studentId = studentService.kreiraj(s);
        Prijava p = new Prijava();
        p.setStudentId(studentId);
        p.setAkademskaGodinaId(agId);
        p.setFakultet("Ekonomski fakultet");
        p.setGodinaStudijaCiklus("I");
        p.setDatumPrijave(LocalDate.of(2026, 9, 9));
        return prijavaService.kreiraj(p);
    }

    private long zaduzi(long prijavaId, long sobaId, LocalDate datum) {
        return smjestajDao.insert(new Smjestaj(prijavaId, sobaId, datum, null, null));
    }

    @Test
    void insertFindUpdateDelete() {
        uTransakciji(() -> {
            long id = sobaDao.insert(new Soba(null, "IT901", SPRAT, 3, TipSobe.ZENSKA, StatusSobe.AKTIVNA,
                    "nova soba"));

            Soba s = sobaDao.findById(id).orElseThrow();
            assertEquals("IT901", s.getBroj());
            assertEquals(SPRAT, s.getSprat());
            assertEquals(3, s.getKapacitet());
            assertEquals(TipSobe.ZENSKA, s.getTip());
            assertEquals(StatusSobe.AKTIVNA, s.getStatus());
            assertEquals("nova soba", s.getNapomena());
            assertNotNull(s.getKreirano());
            assertNotNull(s.getIzmijenjeno());
            assertEquals(id, sobaDao.findByBroj("IT901").orElseThrow().getId());

            s.setBroj("IT902");
            s.setKapacitet(4);
            s.setTip(TipSobe.MUSKA);
            s.setStatus(StatusSobe.RENOVIRANJE);
            s.setNapomena(null);
            sobaDao.update(s);

            Soba izmijenjena = sobaDao.findById(id).orElseThrow();
            assertEquals("IT902", izmijenjena.getBroj());
            assertEquals(4, izmijenjena.getKapacitet());
            assertEquals(TipSobe.MUSKA, izmijenjena.getTip());
            assertEquals(StatusSobe.RENOVIRANJE, izmijenjena.getStatus());
            assertNull(izmijenjena.getNapomena());
            assertTrue(sobaDao.findByBroj("IT901").isEmpty());

            sobaDao.delete(id);
            assertTrue(sobaDao.findById(id).isEmpty());
            assertTrue(sobaDao.findAll().stream().noneMatch(x -> x.getId() == id));
        });
    }

    @Test
    void bazaNeDozvoljavaIstiBrojIKapacitetVanOpsega() {
        uTransakciji(() -> {
            soba("IT910", 2, TipSobe.MUSKA);

            IllegalStateException dupli = assertThrows(IllegalStateException.class,
                    () -> soba("IT910", 3, TipSobe.ZENSKA));
            assertTrue(dupli.getCause().getMessage().contains("uk_soba_broj"), dupli.getCause().getMessage());

            IllegalStateException kapacitet = assertThrows(IllegalStateException.class,
                    () -> soba("IT911", 11, TipSobe.MUSKA));
            assertTrue(kapacitet.getCause().getMessage().contains("ck_soba_kapacitet"),
                    kapacitet.getCause().getMessage());
        });
    }

    /** Pregled po spratovima: brojevi se sortiraju numerički, a ne kao tekst. */
    @Test
    void findBySpratSortiraBrojeveNumericki() {
        uTransakciji(() -> {
            soba("910", 2, TipSobe.MUSKA);
            soba("92", 2, TipSobe.MUSKA);
            soba("88", 2, TipSobe.MUSKA);

            assertEquals(List.of("88", "92", "910"),
                    sobaDao.findBySprat(SPRAT).stream().map(Soba::getBroj).toList());
            assertTrue(sobaDao.findBySprat(SPRAT).stream().allMatch(s -> s.getSprat() == SPRAT));
        });
    }

    /** Zauzeto broji samo aktivne smještaje (datum_razduzenja IS NULL); spol stanara iz studenta. */
    @Test
    void popunjenostBrojiSamoAktivneStanare() {
        uTransakciji(() -> {
            long soba = soba("IT920", 3, TipSobe.MUSKA);
            long prazna = soba("IT921", 2, TipSobe.ZENSKA);
            long a = prijava("9900002000001", "Itprvi", Spol.M);
            long b = prijava("9900002000002", "Itdrugi", Spol.M);
            zaduzi(a, soba, LocalDate.of(2026, 10, 1));
            long sb = zaduzi(b, soba, LocalDate.of(2026, 10, 2));
            smjestajDao.razduzi(sb, LocalDate.of(2026, 12, 1), RazlogRazduzenja.ISELJENJE);

            PopunjenostSobe p = sobaDao.findPopunjenost(soba).orElseThrow();
            assertEquals(1, p.zauzeto());
            assertEquals(2, p.slobodno());
            assertEquals(Spol.M, p.spolStanara());

            PopunjenostSobe q = sobaDao.findPopunjenost(prazna).orElseThrow();
            assertEquals(0, q.zauzeto());
            assertNull(q.spolStanara());

            List<PopunjenostSobe> sprat = sobaDao.findPopunjenost().stream()
                    .filter(x -> x.soba().getSprat() == SPRAT).toList();
            assertEquals(List.of("IT920", "IT921"), sprat.stream().map(x -> x.soba().getBroj()).toList());
            assertEquals(1, sprat.get(0).zauzeto());
            assertTrue(sobaDao.findPopunjenost(-1L).isEmpty());
        });
    }

    /** Pravilo brisanja: soba koja je ikad imala smještaj se ne briše (i baza to ne dozvoljava). */
    @Test
    void imaSmjestajIBrisanjeSobeSaSmjestajem() {
        uTransakciji(() -> {
            long soba = soba("IT930", 2, TipSobe.ZENSKA);
            long prazna = soba("IT931", 2, TipSobe.ZENSKA);
            long a = prijava("9900002000011", "Itbivsa", Spol.Z);
            long s = zaduzi(a, soba, LocalDate.of(2026, 10, 1));
            smjestajDao.razduzi(s, LocalDate.of(2026, 11, 1), RazlogRazduzenja.ISELJENJE);

            assertTrue(sobaDao.imaSmjestaj(soba));
            assertFalse(sobaDao.imaSmjestaj(prazna));
            assertThrows(IllegalStateException.class, () -> sobaDao.delete(soba));
            assertTrue(sobaDao.findById(soba).isPresent());
        });
    }

    /** Stanari su aktivni, historija razduženi (najnoviji prvi), premještaj pokazuje novu sobu. */
    @Test
    void stanariIHistorija() {
        uTransakciji(() -> {
            long soba = soba("IT940", 3, TipSobe.MUSKA);
            long druga = soba("IT941", 3, TipSobe.MUSKA);
            long a = prijava("9900002000021", "Itstanar", Spol.M);
            long b = prijava("9900002000022", "Itiseljen", Spol.M);
            long c = prijava("9900002000023", "Itpremjesten", Spol.M);
            zaduzi(a, soba, LocalDate.of(2026, 10, 1));
            long sb = zaduzi(b, soba, LocalDate.of(2026, 10, 1));
            long sc = zaduzi(c, soba, LocalDate.of(2026, 10, 1));
            smjestajDao.razduzi(sb, LocalDate.of(2026, 11, 1), RazlogRazduzenja.ISELJENJE);
            smjestajDao.razduzi(sc, LocalDate.of(2026, 12, 1), RazlogRazduzenja.PREMJESTAJ);
            zaduzi(c, druga, LocalDate.of(2026, 12, 1));

            List<StanarSobe> stanari = sobaDao.findStanari(soba);
            assertEquals(1, stanari.size());
            StanarSobe st = stanari.getFirst();
            assertEquals(a, st.prijavaId());
            assertTrue(st.isAktivan());
            assertEquals("Itstanar (Roditelj) Test", st.getPunoIme());
            assertEquals(LocalDate.of(2026, 10, 1), st.datumZaduzenja());

            List<StanarSobe> historija = sobaDao.findHistorija(soba);
            assertEquals(List.of("Itpremjesten", "Itiseljen"), historija.stream().map(StanarSobe::prezime).toList());
            assertEquals("premješten → IT941", historija.get(0).getRazlogPrikaz());
            assertEquals(RazlogRazduzenja.ISELJENJE, historija.get(1).razlogRazduzenja());
            assertNull(historija.get(1).premjestenUSobu());

            assertEquals(List.of("Itpremjesten"),
                    sobaDao.findStanari(druga).stream().map(StanarSobe::prezime).toList());
            assertTrue(sobaDao.findHistorija(druga).isEmpty());
        });
    }

    @Test
    void zakljucajZaIzmjenuVracaSobuIliBaca() {
        uTransakciji(() -> {
            long soba = soba("IT950", 2, TipSobe.MUSKA);

            assertEquals("IT950", sobaDao.zakljucajZaIzmjenu(soba).getBroj());
            assertThrows(IllegalStateException.class, () -> sobaDao.zakljucajZaIzmjenu(-1L));
        });
    }

    private static String env(String kljuc, String podrazumijevano) {
        String v = System.getenv(kljuc);
        return v == null || v.isBlank() ? podrazumijevano : v;
    }
}
