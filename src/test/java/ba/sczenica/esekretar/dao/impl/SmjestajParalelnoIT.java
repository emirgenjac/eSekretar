package ba.sczenica.esekretar.dao.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;
import static org.junit.jupiter.api.Assumptions.abort;

import ba.sczenica.esekretar.model.Prijava;
import ba.sczenica.esekretar.model.Soba;
import ba.sczenica.esekretar.model.Spol;
import ba.sczenica.esekretar.model.StatusSobe;
import ba.sczenica.esekretar.model.Student;
import ba.sczenica.esekretar.model.TelefonRoditelja;
import ba.sczenica.esekretar.model.TipSobe;
import ba.sczenica.esekretar.service.PoslovnoPraviloException;
import ba.sczenica.esekretar.service.PrijavaService;
import ba.sczenica.esekretar.service.SmjestajService;
import ba.sczenica.esekretar.service.StudentService;
import ba.sczenica.esekretar.util.TransactionManager;
import com.zaxxer.hikari.HikariDataSource;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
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
 * BUGOVI.md 12: zaduženja i premještaji u istu sobu, pokrenuti u isto vrijeme, ne smiju prepuniti sobu
 * niti u nju staviti oba spola. Paralelne transakcije moraju vidjeti tuđe potvrđene upise, pa test radi
 * nad trajnim podacima i na kraju ih briše (studenti s JMBG-om 9900012..., sobe ITP.. na spratu 9).
 * CI postavlja DB_URL i tada je pad obavezan; lokalno, bez baze na 3307, test se preskače.
 */
class SmjestajParalelnoIT {

    private static final String DEFAULT_URL =
            "jdbc:mysql://127.0.0.1:3307/esekretar?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Europe/Sarajevo";

    private static final String JMBG = "9900012";
    private static final int NITI = 6;
    private static final int PONAVLJANJA = 5;
    private static final LocalDate DATUM = LocalDate.of(2026, 10, 1);

    private static HikariDataSource ds;

    private TransactionManager tx;
    private JdbcSmjestajDao smjestajDao;
    private JdbcSobaDao sobaDao;
    private StudentService studentService;
    private PrijavaService prijavaService;
    private SmjestajService smjestajService;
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
        ds.setMaximumPoolSize(NITI + 2);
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
        smjestajDao = new JdbcSmjestajDao(tx);
        sobaDao = new JdbcSobaDao(tx);
        JdbcAkademskaGodinaDao godinaDao = new JdbcAkademskaGodinaDao(tx);
        studentService = new StudentService(new JdbcStudentDao(tx), new JdbcStudentPregledDao(tx),
                new JdbcFotografijaDao(tx), new JdbcSifarnikDao(tx), tx);
        prijavaService = new PrijavaService(new JdbcPrijavaDao(tx), new JdbcPrijavaStatusHistorijaDao(tx), tx,
                () -> null);
        smjestajService = new SmjestajService(smjestajDao, sobaDao, godinaDao, prijavaService, tx, () -> null);
        agId = godinaDao.findAll().stream().filter(g -> g.getNaziv().equals("2026/2027")).findFirst()
                .orElseThrow().getId();
        obrisiTestnePodatke();
    }

    @AfterEach
    void pocisti() {
        obrisiTestnePodatke();
    }

    @Test
    void paralelnaZaduzenjaNePrepunjujuSobu() throws Exception {
        for (int krug = 0; krug < PONAVLJANJA; krug++) {
            long soba = soba(2);
            List<Long> prijave = new ArrayList<>();
            for (int i = 0; i < NITI; i++) {
                prijave.add(prijava(Spol.M));
            }

            int uspjelo = paralelno(prijave.stream()
                    .<Callable<Long>>map(p -> () -> smjestajService.zaduzi(p, soba, DATUM)).toList());

            assertEquals(2, uspjelo, "krug " + krug);
            assertEquals(2, smjestajDao.brojAktivnih(soba), "krug " + krug);
        }
    }

    @Test
    void paralelnaZaduzenjaNeMijesajuSpolove() throws Exception {
        for (int krug = 0; krug < PONAVLJANJA; krug++) {
            long soba = soba(NITI);
            List<Long> prijave = new ArrayList<>();
            for (int i = 0; i < NITI; i++) {
                prijave.add(prijava(i % 2 == 0 ? Spol.M : Spol.Z));
            }

            paralelno(prijave.stream()
                    .<Callable<Long>>map(p -> () -> smjestajService.zaduzi(p, soba, DATUM)).toList());

            List<Spol> spolovi = smjestajDao.findSpoloviStanara(soba);
            assertTrue(spolovi.size() == 1, "krug " + krug + ": u sobi stanuju " + spolovi);
            assertEquals(NITI / 2, smjestajDao.brojAktivnih(soba), "krug " + krug);
        }
    }

    @Test
    void paralelniPremjestajiNePrepunjujuSobu() throws Exception {
        for (int krug = 0; krug < PONAVLJANJA; krug++) {
            long cilj = soba(1);
            List<Long> prijave = new ArrayList<>();
            for (int i = 0; i < NITI; i++) {
                long p = prijava(Spol.M);
                smjestajService.zaduzi(p, soba(1), DATUM);
                prijave.add(p);
            }

            int uspjelo = paralelno(prijave.stream().<Callable<Long>>map(p -> () -> {
                smjestajService.premjesti(p, cilj, DATUM.plusDays(10));
                return p;
            }).toList());

            assertEquals(1, uspjelo, "krug " + krug);
            assertEquals(1, smjestajDao.brojAktivnih(cilj), "krug " + krug);
        }
    }

    /** Pokrene sve poslove u isto vrijeme i vrati koliko ih je prošlo; odbijeni moraju biti poslovno pravilo. */
    private int paralelno(List<Callable<Long>> poslovi) throws Exception {
        CyclicBarrier start = new CyclicBarrier(poslovi.size());
        ExecutorService pool = Executors.newFixedThreadPool(poslovi.size());
        try {
            List<Future<Long>> rezultati = new ArrayList<>();
            for (Callable<Long> posao : poslovi) {
                rezultati.add(pool.submit(() -> {
                    start.await();
                    return posao.call();
                }));
            }
            int uspjelo = 0;
            for (Future<Long> f : rezultati) {
                try {
                    f.get(30, TimeUnit.SECONDS);
                    uspjelo++;
                } catch (java.util.concurrent.ExecutionException e) {
                    if (!(e.getCause() instanceof PoslovnoPraviloException)) {
                        throw e;
                    }
                }
            }
            return uspjelo;
        } finally {
            pool.shutdownNow();
        }
    }

    private long soba(int kapacitet) {
        return sobaDao.insert(new Soba(null, "ITP" + (++brojac), 9, kapacitet, TipSobe.MUSKA,
                StatusSobe.AKTIVNA, null));
    }

    private long prijava(Spol spol) {
        Student s = new Student();
        s.setPrezime("Itparalelno");
        s.setIme("Test");
        s.setImeRoditelja("Roditelj");
        s.setSpol(spol);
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
        return prijavaService.kreiraj(p);
    }

    private void obrisiTestnePodatke() {
        tx.inTransaction(() -> {
            izvrsi("DELETE sm FROM smjestaj sm JOIN prijava p ON p.id = sm.prijava_id "
                    + "JOIN student s ON s.id = p.student_id WHERE s.jmbg LIKE '" + JMBG + "%'");
            izvrsi("DELETE FROM student WHERE jmbg LIKE '" + JMBG + "%'");
            izvrsi("DELETE FROM soba WHERE broj LIKE 'ITP%'");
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
