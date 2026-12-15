package ba.sczenica.esekretar.dao.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;
import static org.junit.jupiter.api.Assumptions.abort;

import ba.sczenica.esekretar.model.AkademskaGodina;
import ba.sczenica.esekretar.service.AkademskaGodinaService;
import ba.sczenica.esekretar.service.CijenaService;
import ba.sczenica.esekretar.service.PoslovnoPraviloException;
import ba.sczenica.esekretar.service.ValidacijaException;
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
 * BUGOVI.md 9: dvije AG kreirane u isto vrijeme ne smiju obje proći provjeru naziva i preklapanja.
 * Paralelne transakcije moraju vidjeti tuđe potvrđene upise, pa test radi nad trajnim podacima i
 * na kraju briše AG od 2031. nadalje. CI postavlja DB_URL i tada je pad obavezan; lokalno, bez baze
 * na 3307, test se preskače.
 */
class AkademskaGodinaParalelnoIT {

    private static final String DEFAULT_URL =
            "jdbc:mysql://127.0.0.1:3307/esekretar?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Europe/Sarajevo";

    private static final int PONAVLJANJA = 5;

    private static HikariDataSource ds;

    private TransactionManager tx;
    private JdbcAkademskaGodinaDao godinaDao;
    private AkademskaGodinaService servis;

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
        ds.setMaximumPoolSize(6);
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
        godinaDao = new JdbcAkademskaGodinaDao(tx);
        JdbcCijenaSmjestajaDao cijenaDao = new JdbcCijenaSmjestajaDao(tx);
        servis = new AkademskaGodinaService(godinaDao, cijenaDao, new CijenaService(cijenaDao, godinaDao, () -> null), tx);
        obrisiTestnePodatke();
    }

    @AfterEach
    void pocisti() {
        obrisiTestnePodatke();
    }

    @Test
    void istaAgUIstoVrijemeNastaneSamoJednom() throws Exception {
        for (int krug = 0; krug < PONAVLJANJA; krug++) {
            int uspjelo = paralelno(List.of(
                    ag(LocalDate.of(2031, 10, 1), LocalDate.of(2032, 7, 15)),
                    ag(LocalDate.of(2031, 9, 1), LocalDate.of(2032, 6, 30)),
                    ag(LocalDate.of(2031, 10, 15), LocalDate.of(2032, 7, 1))));

            assertEquals(1, uspjelo, "krug " + krug);
            assertEquals(1, testneAg().size(), "krug " + krug);
            obrisiTestnePodatke();
        }
    }

    /** Primjer iz BUGOVI.md 9: druga AG počinje prije kraja prve. Obje ne smiju ostati u bazi. */
    @Test
    void preklapajuceAgUIstoVrijemeNeNastajuObje() throws Exception {
        for (int krug = 0; krug < PONAVLJANJA; krug++) {
            int uspjelo = paralelno(List.of(
                    ag(LocalDate.of(2031, 10, 1), LocalDate.of(2032, 7, 15)),
                    ag(LocalDate.of(2032, 7, 1), LocalDate.of(2033, 6, 30))));

            assertTrue(uspjelo <= 1, "krug " + krug + ": nastalo je " + uspjelo + " AG");
            List<AkademskaGodina> nove = testneAg();
            for (int i = 1; i < nove.size(); i++) {
                assertTrue(nove.get(i).getDatumOd().isAfter(nove.get(i - 1).getDatumDo()),
                        "krug " + krug + ": preklapaju se " + nove);
            }
            obrisiTestnePodatke();
        }
    }

    private Callable<Long> ag(LocalDate od, LocalDate doDatuma) {
        return () -> servis.kreiraj(new AkademskaGodina(null, od, doDatuma));
    }

    /**
     * Pokrene sve poslove u isto vrijeme i vrati koliko ih je prošlo. Odbijeni moraju biti poslovno
     * pravilo ili validacija (pravila perioda iz BUGOVI.md 8 mogu odbiti drugi primjer i bez trke).
     */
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
                } catch (ExecutionException e) {
                    if (!(e.getCause() instanceof PoslovnoPraviloException)
                            && !(e.getCause() instanceof ValidacijaException)) {
                        throw e;
                    }
                }
            }
            return uspjelo;
        } finally {
            pool.shutdownNow();
        }
    }

    private List<AkademskaGodina> testneAg() {
        return godinaDao.findAll().stream().filter(g -> g.getDatumOd().getYear() >= 2031).toList();
    }

    private void obrisiTestnePodatke() {
        for (AkademskaGodina g : testneAg()) {
            godinaDao.delete(g.getId());
        }
    }

    private static String env(String kljuc, String podrazumijevano) {
        String v = System.getenv(kljuc);
        return v == null || v.isBlank() ? podrazumijevano : v;
    }
}
