package ba.sczenica.esekretar.dao.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;
import static org.junit.jupiter.api.Assumptions.abort;

import ba.sczenica.esekretar.model.AkademskaGodina;
import ba.sczenica.esekretar.model.KandidatZaPrenos;
import ba.sczenica.esekretar.model.Prijava;
import ba.sczenica.esekretar.model.PrijavaStatusHistorija;
import ba.sczenica.esekretar.model.RezultatPrenosa;
import ba.sczenica.esekretar.model.Soba;
import ba.sczenica.esekretar.model.Spol;
import ba.sczenica.esekretar.model.StatusPrijave;
import ba.sczenica.esekretar.model.StatusSobe;
import ba.sczenica.esekretar.model.Student;
import ba.sczenica.esekretar.model.TipSobe;
import ba.sczenica.esekretar.service.PoslovnoPraviloException;
import ba.sczenica.esekretar.service.PrenosService;
import ba.sczenica.esekretar.service.PrijavaService;
import ba.sczenica.esekretar.service.SmjestajService;
import ba.sczenica.esekretar.service.StudentService;
import ba.sczenica.esekretar.util.TransactionManager;
import com.zaxxer.hikari.HikariDataSource;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * M-04 prenos nad MySQL-om (FR-13, NFR-05). Prvi test radi u transakciji koja se poništi. Drugi provjerava
 * da greška usred prenosa vrati sve, pa zato upisuje stvarno i na kraju sam počisti za sobom.
 */
class PrenosIT {

    private static final String DEFAULT_URL =
            "jdbc:mysql://127.0.0.1:3307/esekretar?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Europe/Sarajevo";

    private static final class Ponisti extends RuntimeException {
    }

    private static HikariDataSource ds;

    private TransactionManager tx;
    private JdbcSobaDao sobaDao;
    private JdbcAkademskaGodinaDao godinaDao;
    private StudentService studentService;
    private PrijavaService prijavaService;
    private SmjestajService smjestajService;
    private PrenosService prenosService;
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
        godinaDao = new JdbcAkademskaGodinaDao(tx);
        studentService = new StudentService(new JdbcStudentDao(tx), new JdbcStudentPregledDao(tx),
                new JdbcFotografijaDao(tx), new JdbcSifarnikDao(tx), tx);
        prijavaService = new PrijavaService(new JdbcPrijavaDao(tx), new JdbcPrijavaStatusHistorijaDao(tx), tx,
                () -> null);
        smjestajService = new SmjestajService(new JdbcSmjestajDao(tx), sobaDao, godinaDao, prijavaService, tx,
                () -> null);
        prenosService = new PrenosService(new JdbcPrenosDao(tx), godinaDao, prijavaService, null, tx);
        agId = godinaDao.findAll().stream().filter(g -> g.getNaziv().equals("2026/2027")).findFirst()
                .orElseThrow().getId();
    }

    @Test
    void prenosPraviNovePrijaveIStaraOstajeKakvaJeste() {
        assertThrows(Ponisti.class, () -> tx.inTransaction(() -> {
            long cilj = novaGodina(2038);
            long soba = sobaDao.insert(new Soba(null, "IT60", 9, 2, TipSobe.MUSKA, StatusSobe.AKTIVNA, null));

            long primljen = prijava("Itprenosa", "Amar", "9900006000001", "II", 4);
            smjestajService.zaduzi(primljen, soba, LocalDate.of(2026, 10, 3), "2651", null);
            long zavrsna = prijava("Itprenosb", "Dino", "9900006000002", "IV", 4);
            prijavaService.promijeniStatus(zavrsna, StatusPrijave.PRIMLJEN, null);
            long vecIma = prijava("Itprenosc", "Emin", "9900006000003", "I", 4);
            Prijava uCilju = new Prijava();
            uCilju.setStudentId(prijavaService.getPrijava(vecIma).getStudentId());
            uCilju.setAkademskaGodinaId(cilj);
            prijavaService.kreiraj(uCilju);

            Map<Long, KandidatZaPrenos> k = prenosService.getKandidati(agId, cilj).stream()
                    .collect(Collectors.toMap(KandidatZaPrenos::prijavaId, Function.identity()));
            assertEquals("IT60", k.get(primljen).zadnjaSoba());
            assertTrue(k.get(primljen).primljenIliIseljen());
            assertTrue(k.get(zavrsna).zavrsnaGodina());
            assertFalse(k.get(vecIma).mozeSePrenijeti());

            RezultatPrenosa r = prenosService.prenesi(agId, cilj, List.of(primljen, zavrsna, vecIma),
                    PrenosService.Opcije.PODRAZUMIJEVANO);
            assertEquals(2, r.preneseno());
            assertEquals(1, r.preskoceno());

            Prijava nova = prijavaService.getPrijava(r.novePrijave().getFirst());
            assertEquals(cilj, nova.getAkademskaGodinaId());
            assertEquals(StatusPrijave.PRIJAVLJEN, nova.getStatus());
            assertEquals(primljen, nova.getPrethodnaPrijavaId());
            assertEquals("III", nova.getGodinaStudijaCiklus());
            assertEquals("2651", nova.getBrojKartice());
            assertNull(nova.getBrojUgovora());
            assertNull(nova.getBodovi());
            assertFalse(nova.isLjekarskoUvjerenje());
            assertEquals("Preneseno iz 2026/2027, soba IT60.", nova.getNapomena());
            assertTrue(smjestajService.getAktivni(nova.getId()).isEmpty(), "soba se ne prenosi");
            assertEquals(List.of("Prenos iz 2026/2027"), prijavaService.getHistorija(nova.getId()).stream()
                    .map(PrijavaStatusHistorija::getNapomena).toList());
            assertEquals("IV", prijavaService.getPrijava(r.novePrijave().get(1)).getGodinaStudijaCiklus());

            Prijava stara = prijavaService.getPrijava(primljen);
            assertEquals(StatusPrijave.PRIMLJEN, stara.getStatus());
            assertTrue(smjestajService.getAktivni(primljen).isPresent());

            // drugi put isti studenti više nisu kandidati za prenos
            assertTrue(prenosService.getKandidati(agId, cilj).stream()
                    .filter(x -> x.prijavaId() == primljen || x.prijavaId() == zavrsna)
                    .noneMatch(KandidatZaPrenos::mozeSePrenijeti));
            throw new Ponisti();
        }));
    }

    @Test
    void greskaUsredPrenosaNeOstavljaNista() throws SQLException {
        Long cilj = null;
        Long studentId = null;
        try {
            cilj = tx.inTransaction(() -> novaGodina(2039));
            long prijavaId = tx.inTransaction(() -> prijava("Itprenosd", "Lejla", "9900006000004", "II", 4));
            studentId = prijavaService.getPrijava(prijavaId).getStudentId();
            Long ciljnaAg = cilj;

            // prva prijava se upiše, druga ne postoji u izvornoj AG -> sve se vraća
            assertThrows(PoslovnoPraviloException.class, () -> prenosService.prenesi(agId, ciljnaAg,
                    List.of(prijavaId, -1L), PrenosService.Opcije.PODRAZUMIJEVANO));

            assertEquals(0, broj("SELECT COUNT(*) FROM prijava WHERE akademska_godina_id = ?", cilj));
            assertTrue(prijavaService.getPrijava(studentId, cilj).isEmpty());
        } finally {
            if (studentId != null) {
                izvrsi("DELETE FROM student WHERE id = ?", studentId);
            }
            if (cilj != null) {
                izvrsi("DELETE FROM akademska_godina WHERE id = ?", cilj);
            }
        }
    }

    private long novaGodina(int pocetak) {
        LocalDate od = LocalDate.of(pocetak, 10, 1);
        return godinaDao.insert(new AkademskaGodina(AkademskaGodina.nazivZa(od), od, LocalDate.of(pocetak + 1, 7, 15)));
    }

    private long prijava(String prezime, String ime, String jmbg, String godina, int trajanje) {
        Student s = new Student();
        s.setPrezime(prezime);
        s.setIme(ime);
        s.setImeRoditelja("Senad");
        s.setSpol(Spol.M);
        s.setJmbg(jmbg);
        long studentId = studentService.kreiraj(s);
        Prijava p = new Prijava();
        p.setStudentId(studentId);
        p.setAkademskaGodinaId(agId);
        p.setFakultet("Politehnički fakultet");
        p.setGodinaStudijaCiklus(godina);
        p.setTrajanjeStudija(trajanje);
        p.setGodinaUpisa(2025);
        p.setBrojUgovora("IT-" + jmbg);
        p.setBrojKartice("2651");
        p.setBodovi(new BigDecimal("40.00"));
        p.setLjekarskoUvjerenje(true);
        return prijavaService.kreiraj(p);
    }

    private static long broj(String sql, Object param) throws SQLException {
        try (Connection c = ds.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setObject(1, param);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getLong(1);
            }
        }
    }

    private static void izvrsi(String sql, Object param) throws SQLException {
        try (Connection c = ds.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setObject(1, param);
            ps.executeUpdate();
        }
    }

    private static String env(String kljuc, String podrazumijevano) {
        String v = System.getenv(kljuc);
        return v == null || v.isBlank() ? podrazumijevano : v;
    }
}
