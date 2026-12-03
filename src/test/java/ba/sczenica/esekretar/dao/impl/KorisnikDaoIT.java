package ba.sczenica.esekretar.dao.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;
import static org.junit.jupiter.api.Assumptions.abort;

import ba.sczenica.esekretar.model.Korisnik;
import ba.sczenica.esekretar.util.PasswordUtil;
import ba.sczenica.esekretar.util.TransactionManager;
import com.zaxxer.hikari.HikariDataSource;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Prijava nad seed nalogom. Upis ide u transakciju koja se poništi, pa se brojač na adminu ne zadrži.
 * Lokalno se preskače ako MySQL na 3307 nije podignut; u CI-ju (DB_URL) pad je obavezan.
 */
class KorisnikDaoIT {

    private static final String DEFAULT_URL =
            "jdbc:mysql://127.0.0.1:3307/esekretar?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Europe/Sarajevo";

    private static final class Ponisti extends RuntimeException {
    }

    private static HikariDataSource ds;

    private TransactionManager tx;
    private JdbcKorisnikDao dao;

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
        Flyway.configure().dataSource(ds).locations("classpath:db/migration").baselineOnMigrate(true).load().migrate();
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
        dao = new JdbcKorisnikDao(tx);
    }

    @Test
    void seedAdminImaBcryptLozinkuAdmin() {
        uTransakciji(() -> {
            Korisnik k = dao.findByEmail("admin@sczenica.ba").orElseThrow();
            assertEquals("Administrator", k.getPrikaznoIme());
            assertTrue(k.isAktivan());
            assertTrue(k.isMoraPromijenitiLozinku());
            assertEquals(0, k.getNeuspjesnePrijave());
            PasswordUtil lozinke = new PasswordUtil();
            assertTrue(lozinke.provjeri("admin", k.getLozinkaHash()));
            assertFalse(lozinke.provjeri("pogresno", k.getLozinkaHash()));
            assertEquals(k.getId(), dao.findById(k.getId()).orElseThrow().getId());
        });
    }

    @Test
    void noviNalogSeVidiUListiIPonisti() {
        uTransakciji(() -> {
            Korisnik k = new Korisnik();
            k.setEmail("test.esk23@sczenica.ba");
            k.setPrikaznoIme("Test nalog");
            k.setLozinkaHash("123456789012345678901234567890123456789012345678901234567890");
            k.setAktivan(false);
            k.setMoraPromijenitiLozinku(true);
            dao.insert(k);

            Korisnik izBaze = dao.findByEmail("test.esk23@sczenica.ba").orElseThrow();
            assertEquals("Test nalog", izBaze.getPrikaznoIme());
            assertFalse(izBaze.isAktivan());
            assertTrue(izBaze.isMoraPromijenitiLozinku());
            izBaze.setPrikaznoIme("Izmijenjen");
            izBaze.setAktivan(true);
            dao.updateNalog(izBaze);
            assertEquals("Izmijenjen", dao.findById(k.getId()).orElseThrow().getPrikaznoIme());
            assertTrue(dao.findAll().stream().map(Korisnik::getEmail).anyMatch("test.esk23@sczenica.ba"::equals));
        });

        assertTrue(dao.findByEmail("test.esk23@sczenica.ba").isEmpty());
    }

    @Test
    void izmjenaBrojacaSePonisti() {
        uTransakciji(() -> {
            Korisnik k = dao.findByEmail("admin@sczenica.ba").orElseThrow();
            k.setNeuspjesnePrijave(3);
            dao.updatePrijava(k);
            assertEquals(3, dao.findByEmail("admin@sczenica.ba").orElseThrow().getNeuspjesnePrijave());
        });

        assertEquals(0, dao.findByEmail("admin@sczenica.ba").orElseThrow().getNeuspjesnePrijave());
    }

    private void uTransakciji(Runnable test) {
        assertThrows(Ponisti.class, () -> tx.inTransaction(() -> {
            test.run();
            throw new Ponisti();
        }));
    }

    private static String env(String key, String fallback) {
        String value = System.getenv(key);
        return value == null || value.isBlank() ? fallback : value;
    }
}
