package ba.sczenica.esekretar.dao.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;
import static org.junit.jupiter.api.Assumptions.abort;

import ba.sczenica.esekretar.model.KarticaUplata;
import ba.sczenica.esekretar.model.Notifikacija;
import ba.sczenica.esekretar.model.Prijava;
import ba.sczenica.esekretar.model.RazlogRazduzenja;
import ba.sczenica.esekretar.model.Soba;
import ba.sczenica.esekretar.model.Spol;
import ba.sczenica.esekretar.model.StatusSobe;
import ba.sczenica.esekretar.model.Student;
import ba.sczenica.esekretar.model.TelefonRoditelja;
import ba.sczenica.esekretar.model.TipSobe;
import ba.sczenica.esekretar.model.Uplata;
import ba.sczenica.esekretar.service.CijenaService;
import ba.sczenica.esekretar.service.NotifikacijaService;
import ba.sczenica.esekretar.service.PrijavaService;
import ba.sczenica.esekretar.service.SmjestajService;
import ba.sczenica.esekretar.service.StudentService;
import ba.sczenica.esekretar.service.UplataService;
import ba.sczenica.esekretar.service.ValidacijaException;
import ba.sczenica.esekretar.util.TransactionManager;
import com.zaxxer.hikari.HikariDataSource;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * N-04 nad pravim MySQL-om (TC-FR12-02, -03, -04, TC-FR18-01). Svaki test radi u transakciji koja se na kraju
 * poništi. CI postavlja DB_URL i tada je pad obavezan; lokalno, bez baze na 3307, test se preskače.
 */
class UplataDaoIT {

    private static final String DEFAULT_URL =
            "jdbc:mysql://127.0.0.1:3307/esekretar?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Europe/Sarajevo";
    private static final BigDecimal CIJENA = new BigDecimal("165.00");
    private static final LocalDate DAN_18_11 = LocalDate.of(2026, 11, 18);

    private static final class Ponisti extends RuntimeException {
    }

    private static HikariDataSource ds;

    private TransactionManager tx;
    private JdbcUplataDao uplataDao;
    private JdbcSobaDao sobaDao;
    private JdbcAkademskaGodinaDao godinaDao;
    private JdbcNotifikacijaDao notifikacijaDao;
    private StudentService studentService;
    private PrijavaService prijavaService;
    private SmjestajService smjestajService;
    private UplataService uplataService;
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
        uplataDao = new JdbcUplataDao(tx);
        sobaDao = new JdbcSobaDao(tx);
        godinaDao = new JdbcAkademskaGodinaDao(tx);
        notifikacijaDao = new JdbcNotifikacijaDao(tx);
        studentService = new StudentService(new JdbcStudentDao(tx), new JdbcStudentPregledDao(tx),
                new JdbcFotografijaDao(tx), new JdbcSifarnikDao(tx), tx);
        prijavaService = new PrijavaService(new JdbcPrijavaDao(tx), new JdbcPrijavaStatusHistorijaDao(tx), tx,
                () -> null);
        smjestajService = new SmjestajService(new JdbcSmjestajDao(tx), sobaDao, godinaDao, prijavaService, tx,
                () -> null);
        uplataService = servis(DAN_18_11);
    }

    private UplataService servis(LocalDate danas) {
        CijenaService cijene = new CijenaService(new JdbcCijenaSmjestajaDao(tx), godinaDao, () -> null);
        return new UplataService(uplataDao, godinaDao, cijene, prijavaService, tx, () -> null,
                new NotifikacijaService(notifikacijaDao),
                Clock.fixed(danas.atStartOfDay(ZoneId.systemDefault()).toInstant(), ZoneId.systemDefault()));
    }

    private void uTransakciji(Runnable test) {
        assertThrows(Ponisti.class, () -> tx.inTransaction(() -> {
            agId = godinaDao.findAll().stream().filter(g -> g.getNaziv().equals("2026/2027")).findFirst()
                    .orElseThrow().getId();
            test.run();
            throw new Ponisti();
        }));
    }

    private long zaduzenaPrijava(String jmbg, String prezime, String brojSobe, LocalDate zaduzen) {
        long soba = sobaDao.insert(new Soba(null, brojSobe, 9, 2, TipSobe.MUSKA, StatusSobe.AKTIVNA, null));
        Student s = new Student();
        s.setPrezime(prezime);
        s.setIme("Test");
        s.setImeRoditelja("Roditelj");
        s.setSpol(Spol.M);
        s.setJmbg(jmbg);
        s.setOpcina("Zenica");
        s.setTelefoniRoditelja(List.of(new TelefonRoditelja("otac", "061 111 222")));
        long studentId = studentService.kreiraj(s);
        Prijava p = new Prijava();
        p.setStudentId(studentId);
        p.setAkademskaGodinaId(agId);
        p.setFakultet("Politehnički fakultet");
        p.setGodinaStudijaCiklus("I");
        p.setDatumPrijave(LocalDate.of(2026, 9, 9));
        long prijava = prijavaService.kreiraj(p);
        smjestajService.zaduzi(prijava, soba, zaduzen);
        return prijava;
    }

    /** TC-FR12-02 */
    @Test
    void bazaNeDozvoljavaDvijeUplateZaIstiMjesec() {
        uTransakciji(() -> {
            long p = zaduzenaPrijava("9900004000001", "Itdupla", "IU1", LocalDate.of(2026, 10, 1));
            uplataDao.insert(new Uplata(p, 11, CIJENA, DAN_18_11));

            IllegalStateException e = assertThrows(IllegalStateException.class,
                    () -> uplataDao.insert(new Uplata(p, 11, CIJENA, DAN_18_11)));
            assertTrue(e.getCause().getMessage().contains("uk_uplata_prijava_mjesec"), e.getCause().getMessage());
        });
    }

    /** TC-FR12-03 */
    @Test
    void bazaNeDozvoljavaUplatuZaAvgustISeptembar() {
        uTransakciji(() -> {
            long p = zaduzenaPrijava("9900004000002", "Itavgust", "IU2", LocalDate.of(2026, 10, 1));
            for (int mjesec : new int[] {8, 9}) {
                IllegalStateException e = assertThrows(IllegalStateException.class,
                        () -> uplataDao.insert(new Uplata(p, mjesec, CIJENA, DAN_18_11)));
                assertTrue(e.getCause().getMessage().contains("ck_uplata_mjesec"), e.getCause().getMessage());
            }
        });
    }

    /** TC-FR12-04 kroz servis: zadužen 05.10., plaćen samo X, stanje 18.11. */
    @Test
    void unosUplateIKarticaDuga() {
        uTransakciji(() -> {
            long p = zaduzenaPrijava("9900004000003", "Itkartica", "IU3", LocalDate.of(2026, 10, 5));
            Long id = uplataService.evidentiraj(p, 10, CIJENA, LocalDate.of(2026, 10, 20), "PR-2026-0412", "gotovina");

            Uplata u = uplataDao.findById(id).orElseThrow();
            assertEquals("PR-2026-0412", u.getBrojPriznanice());
            assertEquals("gotovina", u.getNapomena());
            assertEquals(Optional.of(id), uplataDao.findByPrijavaAndMjesec(p, 10).map(Uplata::getId));

            KarticaUplata k = uplataService.getKartica(p, DAN_18_11);
            assertEquals(new BigDecimal("165.00"), k.dug());
            assertEquals(new BigDecimal("0.00"), k.dugDospjeli());
            assertEquals(List.of(11), k.neplaceniMjeseci());
            assertEquals("IU3", k.soba());
            assertEquals("Itkartica (Roditelj) Test", k.punoIme());

            assertTrue(uplataService.getMatrica(agId, DAN_18_11).stream().anyMatch(r -> r.prijavaId() == p));
            assertTrue(uplataService.getDugovanja(agId, DAN_18_11, true).stream().anyMatch(r -> r.prijavaId() == p));
            assertTrue(uplataDao.zbirUplacenog(agId, LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 31))
                    .compareTo(CIJENA) >= 0);

            u.setIznos(new BigDecimal("150.00"));
            assertThrows(ValidacijaException.class, () -> uplataService.izmijeni(u));
            u.setIznos(CIJENA);
            u.setBrojPriznanice("PR-2026-0413");
            uplataService.izmijeni(u);
            assertEquals("PR-2026-0413", uplataDao.findById(id).orElseThrow().getBrojPriznanice());
            assertEquals(new BigDecimal("165.00"), uplataService.getKartica(p, DAN_18_11).dug());
            uplataService.obrisi(id);
            assertEquals(List.of(), uplataDao.findByPrijava(p));
        });
    }

    /** Java obračun mora dati isto što i pogled v_obracun_prijave (dashboard, izvještaji) za današnji dan. */
    @Test
    void obracunJeIstiKaoUPogledu() {
        uTransakciji(() -> {
            LocalDate danas = LocalDate.now();
            long p = zaduzenaPrijava("9900004000004", "Itpogled", "IU4", LocalDate.of(2026, 10, 5));
            uplataDao.insert(new Uplata(p, 10, CIJENA, LocalDate.of(2026, 10, 20)));
            long r = zaduzenaPrijava("9900004000005", "Itrazduzen", "IU5", LocalDate.of(2026, 10, 1));
            smjestajService.razduzi(r, LocalDate.of(2026, 11, 3), RazlogRazduzenja.ISELJENJE);

            UplataService sada = servis(danas);
            for (long prijava : new long[] {p, r}) {
                KarticaUplata k = sada.getKartica(prijava, danas);
                List<BigDecimal[]> pogled = uplataDao.queryMap(
                        "SELECT dug, dug_dospjeli FROM v_obracun_prijave WHERE prijava_id = ?",
                        rs -> new BigDecimal[] {rs.getBigDecimal(1), rs.getBigDecimal(2)}, prijava);
                assertEquals(0, pogled.getFirst()[0].compareTo(k.dug()), "dug za " + prijava);
                assertEquals(0, pogled.getFirst()[1].compareTo(k.dugDospjeli()), "dug_dospjeli za " + prijava);
            }
        });
    }

    /** TC-FR18-01: zadužen u X, bez uplate za X, 18.11. -> obavijest; poslije uplate za X nestaje. */
    @Test
    void obavijestONeplacenomPrethodnomMjesecu() {
        uTransakciji(() -> {
            godinaDao.postaviAktivnu(agId);
            long p = zaduzenaPrijava("9900004000006", "Itneplatio", "IU6", LocalDate.of(2026, 10, 1));

            assertTrue(uplataService.provjeriNeplacenPrethodniMjesec() >= 1);
            Notifikacija n = notifikacijaDao.aktivnaPoTipu(UplataService.KLJUC_NEPLACEN).orElseThrow();
            assertTrue(n.getPoruka().contains("Itneplatio"), n.getPoruka());
            uplataService.provjeriNeplacenPrethodniMjesec();
            assertEquals(1, notifikacijaDao.lista(100).stream()
                    .filter(x -> x.getTip().equals(UplataService.KLJUC_NEPLACEN) && !x.isProcita()).count());

            uplataService.evidentiraj(p, 10, CIJENA, LocalDate.of(2026, 11, 2));
            Optional<Notifikacija> poslije = notifikacijaDao.aktivnaPoTipu(UplataService.KLJUC_NEPLACEN);
            assertTrue(poslije.isEmpty() || !poslije.get().getPoruka().contains("Itneplatio"));
        });
    }

    private static String env(String kljuc, String podrazumijevano) {
        String v = System.getenv(kljuc);
        return v == null || v.isBlank() ? podrazumijevano : v;
    }
}
