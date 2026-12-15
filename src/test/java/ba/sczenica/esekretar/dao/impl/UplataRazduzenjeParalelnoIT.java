package ba.sczenica.esekretar.dao.impl;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;
import static org.junit.jupiter.api.Assumptions.abort;

import ba.sczenica.esekretar.model.Prijava;
import ba.sczenica.esekretar.model.RazlogRazduzenja;
import ba.sczenica.esekretar.model.Soba;
import ba.sczenica.esekretar.model.Spol;
import ba.sczenica.esekretar.model.StatusSobe;
import ba.sczenica.esekretar.model.Student;
import ba.sczenica.esekretar.model.TelefonRoditelja;
import ba.sczenica.esekretar.model.TipSobe;
import ba.sczenica.esekretar.service.CijenaService;
import ba.sczenica.esekretar.service.NotifikacijaService;
import ba.sczenica.esekretar.service.PoslovnoPraviloException;
import ba.sczenica.esekretar.service.PrijavaService;
import ba.sczenica.esekretar.service.SmjestajService;
import ba.sczenica.esekretar.service.StudentService;
import ba.sczenica.esekretar.service.UplataService;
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
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * BUGOVI.md 11: uplata za XII i razduženje sa 31.10. iste prijave, pokrenuti u isto vrijeme. Jedno mora
 * sačekati drugo; ako razduženje prođe prvo, uplata za XII se odbija. Test radi nad trajnim podacima
 * i na kraju ih briše (studenti s JMBG-om 9900011..., soba ITU1 na spratu 9).
 * CI postavlja DB_URL i tada je pad obavezan; lokalno, bez baze na 3307, test se preskače.
 */
class UplataRazduzenjeParalelnoIT {

    private static final String DEFAULT_URL =
            "jdbc:mysql://127.0.0.1:3307/esekretar?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Europe/Sarajevo";

    private static final String JMBG = "9900011";
    private static final LocalDate ZADUZEN = LocalDate.of(2026, 10, 1);
    private static final LocalDate RAZDUZEN = LocalDate.of(2026, 10, 31);
    private static final LocalDate DANAS = LocalDate.of(2026, 12, 15);
    private static final long CEKANJE_MS = 700;

    private static HikariDataSource ds;

    private TransactionManager tx;
    private JdbcUplataDao uplataDao;
    private JdbcSmjestajDao smjestajDao;
    private PrijavaService prijavaService;
    private SmjestajService smjestajService;
    private UplataService uplataService;
    private StudentService studentService;
    private long sobaId;
    private long agId;
    private int brojac;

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
        ds.setMaximumPoolSize(4);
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
        smjestajDao = new JdbcSmjestajDao(tx);
        JdbcSobaDao sobaDao = new JdbcSobaDao(tx);
        JdbcAkademskaGodinaDao godinaDao = new JdbcAkademskaGodinaDao(tx);
        studentService = new StudentService(new JdbcStudentDao(tx), new JdbcStudentPregledDao(tx),
                new JdbcFotografijaDao(tx), new JdbcSifarnikDao(tx), tx);
        prijavaService = new PrijavaService(new JdbcPrijavaDao(tx), new JdbcPrijavaStatusHistorijaDao(tx), tx,
                () -> null);
        smjestajService = new SmjestajService(smjestajDao, sobaDao, godinaDao, prijavaService, tx, () -> null);
        CijenaService cijene = new CijenaService(new JdbcCijenaSmjestajaDao(tx), godinaDao, () -> null);
        uplataService = new UplataService(uplataDao, godinaDao, cijene, prijavaService, tx, () -> null,
                new NotifikacijaService(new JdbcNotifikacijaDao(tx)),
                Clock.fixed(DANAS.atStartOfDay(ZoneId.systemDefault()).toInstant(), ZoneId.systemDefault()));
        agId = godinaDao.findAll().stream().filter(g -> g.getNaziv().equals("2026/2027")).findFirst()
                .orElseThrow().getId();
        obrisiTestnePodatke();
        sobaId = sobaDao.insert(new Soba(null, "ITU1", 9, 2, TipSobe.MUSKA, StatusSobe.AKTIVNA, null));
    }

    @AfterEach
    void pocisti() {
        obrisiTestnePodatke();
    }

    /** Razduženje još nije potvrđeno kad uplata krene: uplata čeka, pa vidi razduženje i odbija se. */
    @Test
    void uplataCekaRazduzenjeIOdbijaSe() throws Exception {
        long prijava = zaduzenaPrijava();
        CountDownLatch razduzeno = new CountDownLatch(1);
        CountDownLatch potvrdi = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            Future<?> razduzenje = pool.submit(() -> tx.inTransaction(() -> {
                smjestajService.razduzi(prijava, RAZDUZEN, RazlogRazduzenja.ISELJENJE);
                razduzeno.countDown();
                cekaj(potvrdi);
            }));
            assertTrue(razduzeno.await(10, TimeUnit.SECONDS), "razduženje nije stiglo do potvrde");

            Future<Long> uplata = pool.submit(() -> uplataService.evidentiraj(prijava, 12, cijena(prijava), DANAS));
            Thread.sleep(CEKANJE_MS);
            assertFalse(uplata.isDone(), "uplata nije čekala na razduženje");

            potvrdi.countDown();
            razduzenje.get(10, TimeUnit.SECONDS);
            ExecutionException e = assertThrows(ExecutionException.class, () -> uplata.get(10, TimeUnit.SECONDS));
            assertInstanceOf(PoslovnoPraviloException.class, e.getCause());
            assertTrue(uplataDao.findByPrijavaAndMjesec(prijava, 12).isEmpty(), "ostala je uplata za XII");
        } finally {
            potvrdi.countDown();
            pool.shutdownNow();
        }
    }

    /** Uplata još nije potvrđena kad razduženje krene: razduženje čeka i prolazi poslije nje. */
    @Test
    void razduzenjeCekaUplatu() throws Exception {
        long prijava = zaduzenaPrijava();
        CountDownLatch uplaceno = new CountDownLatch(1);
        CountDownLatch potvrdi = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            Future<?> uplata = pool.submit(() -> tx.inTransaction(() -> {
                uplataService.evidentiraj(prijava, 11, cijena(prijava), DANAS);
                uplaceno.countDown();
                cekaj(potvrdi);
            }));
            assertTrue(uplaceno.await(10, TimeUnit.SECONDS), "uplata nije stigla do potvrde");

            Future<?> razduzenje = pool.submit(
                    () -> smjestajService.razduzi(prijava, LocalDate.of(2026, 11, 30), RazlogRazduzenja.ISELJENJE));
            Thread.sleep(CEKANJE_MS);
            assertFalse(razduzenje.isDone(), "razduženje nije čekalo na uplatu");

            potvrdi.countDown();
            uplata.get(10, TimeUnit.SECONDS);
            razduzenje.get(10, TimeUnit.SECONDS);
            assertTrue(smjestajDao.findAktivni(prijava).isEmpty());
            assertTrue(uplataDao.findByPrijavaAndMjesec(prijava, 11).isPresent());
        } finally {
            potvrdi.countDown();
            pool.shutdownNow();
        }
    }

    private static void cekaj(CountDownLatch latch) {
        try {
            if (!latch.await(10, TimeUnit.SECONDS)) {
                throw new IllegalStateException("Test nije pustio transakciju.");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }

    private BigDecimal cijena(long prijava) {
        return uplataService.getPredlozeniIznos(prijava);
    }

    private long zaduzenaPrijava() {
        Student s = new Student();
        s.setPrezime("Ituplata");
        s.setIme("Test");
        s.setImeRoditelja("Roditelj");
        s.setSpol(Spol.M);
        s.setJmbg(JMBG + String.format("%06d", ++brojac));
        s.setOpcina("Visoko");
        s.setTelefoniRoditelja(List.of(new TelefonRoditelja("otac", "061 111 222")));
        long studentId = studentService.kreiraj(s);
        Prijava p = new Prijava();
        p.setStudentId(studentId);
        p.setAkademskaGodinaId(agId);
        p.setFakultet("Ekonomski fakultet");
        p.setGodinaStudijaCiklus("I");
        p.setDatumPrijave(LocalDate.of(2026, 9, 9));
        long prijava = prijavaService.kreiraj(p);
        smjestajService.zaduzi(prijava, sobaId, ZADUZEN);
        return prijava;
    }

    private void obrisiTestnePodatke() {
        tx.inTransaction(() -> {
            String studenti = "JOIN prijava p ON p.id = x.prijava_id JOIN student s ON s.id = p.student_id "
                    + "WHERE s.jmbg LIKE '" + JMBG + "%'";
            izvrsi("DELETE x FROM uplata x " + studenti);
            izvrsi("DELETE x FROM smjestaj x " + studenti);
            izvrsi("DELETE FROM student WHERE jmbg LIKE '" + JMBG + "%'");
            izvrsi("DELETE FROM soba WHERE broj = 'ITU1'");
        });
    }

    private void izvrsi(String sql) {
        try {
            Connection c = tx.getConnection();
            try (var ps = c.prepareStatement(sql)) {
                ps.executeUpdate();
            } finally {
                tx.release(c);
            }
        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String env(String kljuc, String podrazumijevano) {
        String v = System.getenv(kljuc);
        return v == null || v.isBlank() ? podrazumijevano : v;
    }
}
