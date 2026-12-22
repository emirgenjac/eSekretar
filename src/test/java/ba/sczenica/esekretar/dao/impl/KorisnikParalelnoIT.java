package ba.sczenica.esekretar.dao.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.fail;
import static org.junit.jupiter.api.Assumptions.abort;

import ba.sczenica.esekretar.model.Korisnik;
import ba.sczenica.esekretar.service.Audit;
import ba.sczenica.esekretar.service.KorisnikService;
import ba.sczenica.esekretar.service.PoslovnoPraviloException;
import ba.sczenica.esekretar.service.Session;
import ba.sczenica.esekretar.util.PasswordUtil;
import ba.sczenica.esekretar.util.TransactionManager;
import com.zaxxer.hikari.HikariDataSource;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.SQLException;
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
 * BUGOVI.md 24: dva naloga istovremeno deaktiviraju jedan drugog, a drugih aktivnih nema. Najviše jedna
 * deaktivacija smije proći, pa uvijek ostaje bar jedan aktivan nalog. Ostali nalozi se za vrijeme testa
 * privremeno isključe i na kraju vrate. CI postavlja DB_URL i tada je pad obavezan; lokalno, bez baze
 * na 3307, test se preskače.
 */
class KorisnikParalelnoIT {

    private static final String DEFAULT_URL =
            "jdbc:mysql://127.0.0.1:3307/esekretar?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Europe/Sarajevo";

    private static final String PREFIKS = "it-paralelno-";
    private static final int PONAVLJANJA = 5;

    private static HikariDataSource ds;

    private TransactionManager tx;
    private JdbcKorisnikDao dao;
    private KorisnikService servis;
    private final List<Long> iskljuceni = new ArrayList<>();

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
    void setUp() throws SQLException {
        tx = new TransactionManager(ds);
        dao = new JdbcKorisnikDao(tx);
        servis = new KorisnikService(dao, new PasswordUtil(), new Session(), Audit.NISTA, tx);
        obrisiTestneNaloge();
        for (Korisnik k : dao.findAll()) {
            if (k.isAktivan()) {
                iskljuceni.add(k.getId());
                postaviAktivan(k.getId(), false);
            }
        }
    }

    @AfterEach
    void pocisti() throws SQLException {
        obrisiTestneNaloge();
        for (Long id : iskljuceni) {
            postaviAktivan(id, true);
        }
        iskljuceni.clear();
    }

    @Test
    void dvaNalogaKojaGaseJedanDrugogOstaveBarJedanAktivan() throws Exception {
        for (int krug = 0; krug < PONAVLJANJA; krug++) {
            Korisnik a = noviNalog(PREFIKS + "a" + krug + "@sczenica.ba");
            Korisnik b = noviNalog(PREFIKS + "b" + krug + "@sczenica.ba");

            int uspjelo = paralelno(List.of(deaktiviraj(a), deaktiviraj(b)));

            long aktivnih = dao.findAll().stream().filter(Korisnik::isAktivan).count();
            assertEquals(1, uspjelo, "krug " + krug);
            assertEquals(1, aktivnih, "krug " + krug);
            obrisiTestneNaloge();
        }
    }

    private Callable<Korisnik> deaktiviraj(Korisnik k) {
        return () -> servis.sacuvaj(k.getId(), k.getEmail(), k.getPrikaznoIme(), "", "", false);
    }

    private Korisnik noviNalog(String email) {
        Korisnik k = new Korisnik();
        k.setEmail(email);
        k.setPrikaznoIme("Test paralelno");
        k.setAktivan(true);
        k.setLozinkaHash("x");
        k.setMoraPromijenitiLozinku(false);
        k.setId(dao.insert(k));
        return k;
    }

    /** Pokrene sve poslove u isto vrijeme i vrati koliko ih je prošlo; odbijeni moraju biti poslovno pravilo. */
    private int paralelno(List<Callable<Korisnik>> poslovi) throws Exception {
        CyclicBarrier start = new CyclicBarrier(poslovi.size());
        ExecutorService pool = Executors.newFixedThreadPool(poslovi.size());
        try {
            List<Future<Korisnik>> rezultati = new ArrayList<>();
            for (Callable<Korisnik> posao : poslovi) {
                rezultati.add(pool.submit(() -> {
                    start.await();
                    return posao.call();
                }));
            }
            int uspjelo = 0;
            for (Future<Korisnik> f : rezultati) {
                try {
                    f.get(30, TimeUnit.SECONDS);
                    uspjelo++;
                } catch (ExecutionException e) {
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

    private void postaviAktivan(Long id, boolean aktivan) throws SQLException {
        try (Connection c = ds.getConnection();
             PreparedStatement ps = c.prepareStatement("UPDATE korisnik SET aktivan = ? WHERE id = ?")) {
            ps.setBoolean(1, aktivan);
            ps.setLong(2, id);
            ps.executeUpdate();
        }
    }

    private void obrisiTestneNaloge() throws SQLException {
        try (Connection c = ds.getConnection();
             PreparedStatement ps = c.prepareStatement("DELETE FROM korisnik WHERE email LIKE ?")) {
            ps.setString(1, PREFIKS + "%");
            ps.executeUpdate();
        }
    }

    private static String env(String kljuc, String podrazumijevano) {
        String v = System.getenv(kljuc);
        return v == null || v.isBlank() ? podrazumijevano : v;
    }
}
