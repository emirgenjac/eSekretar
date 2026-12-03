package ba.sczenica.esekretar.dao.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;
import static org.junit.jupiter.api.Assumptions.abort;

import ba.sczenica.esekretar.model.Notifikacija;
import ba.sczenica.esekretar.model.Tema;
import ba.sczenica.esekretar.service.NotifikacijaService;
import ba.sczenica.esekretar.service.PostavkeService;
import ba.sczenica.esekretar.service.Session;
import ba.sczenica.esekretar.util.TransactionManager;
import com.zaxxer.hikari.HikariDataSource;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.List;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Postavke i zvonce nad seed bazom. Upis se poništi. */
class PostavkeNotifikacijaIT {

    private static final String DEFAULT_URL =
            "jdbc:mysql://127.0.0.1:3307/esekretar?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Europe/Sarajevo";

    private static final class Ponisti extends RuntimeException {
    }

    private static HikariDataSource ds;

    private TransactionManager tx;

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
    }

    @Test
    void nazivUstanoveSeSacuvaiPonisti() {
        uTransakciji(() -> {
            JdbcPostavkeDao dao = new JdbcPostavkeDao(tx);
            PostavkeService servis = new PostavkeService(dao, new JdbcKorisnikDao(tx), new Session());
            assertEquals("JU Studentski centar Zenica", servis.nazivUstanove());
            servis.sacuvaj("Test ustanova", "Adresa", null, null, "7", "7");
            assertEquals("Test ustanova", dao.vrijednost(PostavkeService.USTANOVA_NAZIV));
            assertEquals(7, servis.intervalDana());
        });
        assertEquals("JU Studentski centar Zenica",
                new JdbcPostavkeDao(tx).vrijednost(PostavkeService.USTANOVA_NAZIV));
    }

    @Test
    void temaPrijavljenogSePonisti() {
        Tema prije = new JdbcKorisnikDao(tx).findByEmail("admin@sczenica.ba").orElseThrow().getTema();
        Tema nova = prije == Tema.TAMNA ? Tema.SVIJETLA : Tema.TAMNA;
        uTransakciji(() -> {
            JdbcKorisnikDao korisnici = new JdbcKorisnikDao(tx);
            var admin = korisnici.findByEmail("admin@sczenica.ba").orElseThrow();
            Session session = new Session();
            session.otvori(admin, null);
            PostavkeService servis = new PostavkeService(new JdbcPostavkeDao(tx), korisnici, session);
            assertTrue(servis.promijeniTemu(nova));
            assertEquals(nova, korisnici.findById(admin.getId()).orElseThrow().getTema());
        });
        assertEquals(prije, new JdbcKorisnikDao(tx).findByEmail("admin@sczenica.ba").orElseThrow().getTema());
    }

    @Test
    void notifikacijaIstogTipaSeNeDuplira() {
        uTransakciji(() -> {
            NotifikacijaService servis = new NotifikacijaService(new JdbcNotifikacijaDao(tx));
            servis.objavi("BACKUP_ZASTARIO", "Backup", "Nema backupa.");
            servis.objavi("BACKUP_ZASTARIO", "Backup", "I dalje nema.");
            List<Notifikacija> aktivne = servis.lista().stream()
                    .filter(n -> "BACKUP_ZASTARIO".equals(n.getTip()) && !n.isProcita())
                    .toList();
            assertEquals(1, aktivne.size());
            assertEquals("I dalje nema.", aktivne.getFirst().getPoruka());
            servis.ukloni("BACKUP_ZASTARIO");
            assertTrue(servis.lista().stream().noneMatch(n -> "BACKUP_ZASTARIO".equals(n.getTip()) && !n.isProcita()));
        });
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
