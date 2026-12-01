package ba.sczenica.esekretar.dao.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import ba.sczenica.esekretar.model.AkademskaGodina;
import ba.sczenica.esekretar.model.CijenaSmjestaja;
import ba.sczenica.esekretar.service.AkademskaGodinaService;
import ba.sczenica.esekretar.service.CijenaService;
import ba.sczenica.esekretar.service.PoslovnoPraviloException;
import ba.sczenica.esekretar.util.TransactionManager;
import com.zaxxer.hikari.HikariDataSource;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.List;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

/**
 * Integracioni testovi nad pravom MySQL bazom (TC-FR04-01, TC-FR04-05).
 * Pokreću se samo uz -Desekretar.it.url=jdbc:mysql://localhost:3306/esekretar_test
 * (opciono -Desekretar.it.user, -Desekretar.it.password). Baza se briše i migrira ispočetka.
 */
@EnabledIfSystemProperty(named = "esekretar.it.url", matches = "jdbc:.+")
class JdbcAkademskaGodinaDaoTest {

    private static HikariDataSource ds;
    private static Flyway flyway;

    private TransactionManager tx;
    private JdbcAkademskaGodinaDao godinaDao;
    private JdbcCijenaSmjestajaDao cijenaDao;
    private AkademskaGodinaService godinaService;
    private CijenaService cijenaService;

    @BeforeAll
    static void baza() {
        ds = new HikariDataSource();
        ds.setJdbcUrl(System.getProperty("esekretar.it.url"));
        ds.setUsername(System.getProperty("esekretar.it.user", "root"));
        ds.setPassword(System.getProperty("esekretar.it.password", ""));
        flyway = Flyway.configure().dataSource(ds).cleanDisabled(false).load();
    }

    @AfterAll
    static void zatvori() {
        ds.close();
    }

    @BeforeEach
    void setUp() {
        flyway.clean();
        flyway.migrate();
        tx = new TransactionManager(ds);
        godinaDao = new JdbcAkademskaGodinaDao(tx);
        cijenaDao = new JdbcCijenaSmjestajaDao(tx);
        cijenaService = new CijenaService(cijenaDao, godinaDao, () -> null);
        godinaService = new AkademskaGodinaService(godinaDao, cijenaDao, cijenaService, tx);
    }

    @Test
    void seedImaAktivnu2026Sa165() {
        AkademskaGodina aktivna = godinaDao.findAktivna().orElseThrow();
        assertEquals("2026/2027", aktivna.getNaziv());
        assertEquals(LocalDate.of(2026, 10, 1), aktivna.getDatumOd());
        assertEquals(new BigDecimal("165.00"), cijenaService.getCijena(aktivna.getId()));
        assertEquals(List.of(10, 11, 12, 1, 2, 3, 4, 5, 6, 7), godinaService.getMjeseciObracuna());
    }

    /** TC-FR04-01 */
    @Test
    void samoJednaAktivnaAg() throws SQLException {
        Long id = godinaService.kreirajSaCijenom(godinaService.predloziNovu(),
                new BigDecimal("170.00"), LocalDate.of(2026, 9, 1), "UO 12/26");

        godinaService.postaviAktivnu(id);

        AkademskaGodina aktivna = godinaDao.findAktivna().orElseThrow();
        assertEquals("2027/2028", aktivna.getNaziv());
        assertFalse(godinaDao.findByNaziv("2026/2027").orElseThrow().isAktivna());
        try (Connection c = ds.getConnection(); Statement s = c.createStatement()) {
            assertThrows(SQLException.class,
                    () -> s.executeUpdate("UPDATE akademska_godina SET aktivna = TRUE"));
        }
    }

    /** TC-FR04-05 */
    @Test
    void jednaCijenaPoAgIIznosVeciOdNule() throws SQLException {
        Long id = godinaService.kreirajSaCijenom(godinaService.predloziNovu(),
                new BigDecimal("165.00"), null, null);
        try (Connection c = ds.getConnection(); Statement s = c.createStatement()) {
            assertThrows(SQLException.class, () -> s.executeUpdate(
                    "INSERT INTO cijena_smjestaja (akademska_godina_id, iznos) VALUES (" + id + ", 170)"));
            Long novaBezCijene = godinaService.kreiraj(
                    new AkademskaGodina(null, LocalDate.of(2028, 10, 1), LocalDate.of(2029, 7, 15)));
            assertThrows(SQLException.class, () -> s.executeUpdate(
                    "INSERT INTO cijena_smjestaja (akademska_godina_id, iznos) VALUES (" + novaBezCijene + ", 0)"));
        }
    }

    @Test
    void historijaIIzmjenaCijeneUPripremi() {
        Long id = godinaService.kreirajSaCijenom(godinaService.predloziNovu(),
                new BigDecimal("165.00"), null, null);

        cijenaService.postaviCijenu(id, new BigDecimal("170.50"), LocalDate.of(2026, 11, 1), "UO 3/26");

        List<CijenaSmjestaja> historija = cijenaService.getHistorija();
        assertEquals(2, historija.size());
        assertEquals("2027/2028", historija.getFirst().getNazivGodine());
        assertEquals(new BigDecimal("170.50"), historija.getFirst().getIznos());
        assertEquals("UO 3/26", historija.getFirst().getBrojOdluke());
        assertEquals(LocalDate.of(2026, 11, 1), historija.getFirst().getDatumOdluke());
        Long aktivnaId = godinaDao.findAktivna().orElseThrow().getId();
        assertThrows(PoslovnoPraviloException.class,
                () -> cijenaService.postaviCijenu(aktivnaId, new BigDecimal("170.00"), null));
    }

    @Test
    void neuspjelaCijenaPonistavaNovuAg() {
        AkademskaGodina nova = godinaService.predloziNovu();
        // Datum odluke prolazi validaciju, ali korisnik_id ne postoji -> FK greška u istoj transakciji.
        CijenaService losKorisnik = new CijenaService(cijenaDao, godinaDao, () -> 999L);
        AkademskaGodinaService servis = new AkademskaGodinaService(godinaDao, cijenaDao, losKorisnik, tx);

        assertThrows(RuntimeException.class,
                () -> servis.kreirajSaCijenom(nova, new BigDecimal("165.00"), null, null));
        assertTrue(godinaDao.findByNaziv("2027/2028").isEmpty());
    }

    @Test
    void brisanjeIPrijave() {
        Long id = godinaService.kreirajSaCijenom(godinaService.predloziNovu(),
                new BigDecimal("165.00"), null, null);
        assertEquals(0, godinaService.getPregled().getLast().brojPrijava());

        godinaService.obrisi(id);

        assertTrue(godinaDao.findById(id).isEmpty());
        assertTrue(cijenaDao.findByGodina(id).isEmpty());
    }
}
