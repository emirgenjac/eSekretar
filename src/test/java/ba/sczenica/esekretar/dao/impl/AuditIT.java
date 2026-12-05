package ba.sczenica.esekretar.dao.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;
import static org.junit.jupiter.api.Assumptions.abort;

import ba.sczenica.esekretar.model.AkcijaAudita;
import ba.sczenica.esekretar.model.AuditFilter;
import ba.sczenica.esekretar.model.AuditZapis;
import ba.sczenica.esekretar.model.PodrucjeAudita;
import ba.sczenica.esekretar.model.Prijava;
import ba.sczenica.esekretar.model.Soba;
import ba.sczenica.esekretar.model.Spol;
import ba.sczenica.esekretar.model.StatusSobe;
import ba.sczenica.esekretar.model.Student;
import ba.sczenica.esekretar.model.TipSobe;
import ba.sczenica.esekretar.service.AuditService;
import ba.sczenica.esekretar.service.PrijavaService;
import ba.sczenica.esekretar.service.SobaService;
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
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Z-03 historija promjena nad pravim MySQL-om. Svaki test radi u jednoj transakciji koja se na kraju
 * poništi. CI postavlja DB_URL i tada je pad obavezan; lokalno bez baze test se preskače.
 */
class AuditIT {

    private static final String DEFAULT_URL =
            "jdbc:mysql://127.0.0.1:3307/esekretar?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Europe/Sarajevo";

    private static final class Ponisti extends RuntimeException {
    }

    private static HikariDataSource ds;

    private TransactionManager tx;
    private AuditService audit;
    private StudentService studentService;
    private PrijavaService prijavaService;
    private SobaService sobaService;
    private Long korisnikId;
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
        audit = new AuditService(new JdbcAuditDao(tx), () -> korisnikId);
        studentService = new StudentService(new JdbcStudentDao(tx), new JdbcStudentPregledDao(tx),
                new JdbcFotografijaDao(tx), new JdbcSifarnikDao(tx), tx, audit);
        prijavaService = new PrijavaService(new JdbcPrijavaDao(tx), new JdbcPrijavaStatusHistorijaDao(tx), tx,
                () -> korisnikId, audit);
        sobaService = new SobaService(new JdbcSobaDao(tx), tx, audit);
    }

    private void uTransakciji(Runnable test) {
        assertThrows(Ponisti.class, () -> tx.inTransaction(() -> {
            agId = skalar("SELECT id FROM akademska_godina WHERE naziv = '2026/2027'");
            korisnikId = skalar("SELECT MIN(id) FROM korisnik");
            test.run();
            throw new Ponisti();
        }));
    }

    private static Student student(String jmbg, String prezime) {
        Student s = new Student();
        s.setPrezime(prezime);
        s.setIme("Test");
        s.setImeRoditelja("Roditelj");
        s.setSpol(Spol.Z);
        s.setJmbg(jmbg);
        s.setOpcina("Visoko");
        return s;
    }

    private List<AuditZapis> trazi(PodrucjeAudita podrucje, String tekst) {
        return audit.pretrazi(new AuditFilter(null, null, podrucje, null, tekst));
    }

    @Test
    void studentDodavanjeIzmjenaBrisanje() {
        uTransakciji(() -> {
            Long id = studentService.kreiraj(student("9900004000001", "Auditprovjera"));
            Student s = studentService.getStudent(id);
            s.setOpcina("Zenica");
            s.setTelefon("061 123 456");
            studentService.izmijeni(s);
            studentService.obrisi(id);

            List<AuditZapis> redovi = trazi(PodrucjeAudita.STUDENT, "Auditprovjera");
            assertEquals(List.of(AkcijaAudita.BRISANJE, AkcijaAudita.IZMJENA, AkcijaAudita.DODAVANJE),
                    redovi.stream().map(AuditZapis::akcija).toList());
            assertEquals("Dodan student Auditprovjera Test (JMBG 9900004000001)", redovi.get(2).opis());
            assertEquals("Izmijenjen student Auditprovjera Test: općina: Visoko → Zenica; "
                    + "telefon: (prazno) → 061 123 456", redovi.get(1).opis());
            assertEquals("Obrisan student Auditprovjera Test", redovi.get(0).opis());
            assertTrue(redovi.stream().allMatch(r -> id.equals(r.entitetId()) && korisnikId.equals(r.korisnikId())));
            String ime = jedanTekst("SELECT prikazno_ime FROM korisnik WHERE id = ?", korisnikId);
            assertEquals(ime, redovi.getFirst().korisnik());
        });
    }

    @Test
    void prijavaStatusIBodoviSaImenomStudenta() {
        uTransakciji(() -> {
            long s = studentService.kreiraj(student("9900004000002", "Auditprijava"));
            Prijava p = new Prijava();
            p.setStudentId(s);
            p.setAkademskaGodinaId(agId);
            p.setFakultet("Politehnički fakultet");
            p.setBrojUgovora("IT-AUD-1");
            p.setDatumPrijave(LocalDate.of(2026, 9, 9));
            long prijavaId = prijavaService.kreiraj(p);
            prijavaService.izmijeniBodove(prijavaId, new BigDecimal("41.5"));
            prijavaService.staviNaListuCekanja(prijavaId);

            List<AuditZapis> redovi = trazi(PodrucjeAudita.PRIJAVA, "Auditprijava");
            assertEquals(List.of(AkcijaAudita.PROMJENA_STATUSA, AkcijaAudita.IZMJENA, AkcijaAudita.DODAVANJE),
                    redovi.stream().map(AuditZapis::akcija).toList());
            assertEquals("Nova prijava: Auditprijava Test, ugovor IT-AUD-1", redovi.get(2).opis());
            assertEquals("Izmijenjeni bodovi: Auditprijava Test: bodovi: (prazno) → 41,50", redovi.get(1).opis());
            assertTrue(redovi.get(0).opis().startsWith("Auditprijava Test: "), redovi.get(0).opis());
            assertTrue(redovi.get(0).opis().endsWith("(bodovi 41,50)"), redovi.get(0).opis());
        });
    }

    @Test
    void filteriDatumKorisnikTekst() {
        uTransakciji(() -> {
            Long id = sobaService.kreiraj(new Soba(null, "AUD-1", 2, 2, TipSobe.MUSKA, StatusSobe.AKTIVNA, null));
            Soba s = sobaService.getSoba(id).orElseThrow();
            s.setKapacitet(3);
            sobaService.izmijeni(s);

            List<AuditZapis> soba = trazi(PodrucjeAudita.SOBA, "AUD-1");
            assertEquals(2, soba.size());
            assertEquals("Izmijenjena soba AUD-1: kapacitet: 2 → 3", soba.getFirst().opis());

            LocalDate danas = LocalDate.now();
            assertEquals(2, audit.pretrazi(new AuditFilter(danas.minusDays(1), danas.plusDays(1),
                    PodrucjeAudita.SOBA, korisnikId, "aud-1")).size());
            assertTrue(audit.pretrazi(new AuditFilter(danas.plusDays(2), null, null, null, "AUD-1")).isEmpty());
            assertTrue(audit.pretrazi(new AuditFilter(null, danas.minusDays(2), null, null, "AUD-1")).isEmpty());
            assertTrue(audit.pretrazi(new AuditFilter(null, null, null, -1L, "AUD-1")).isEmpty());
            assertTrue(trazi(PodrucjeAudita.STUDENT, "AUD-1").isEmpty());
            // % i _ se traže doslovno, ne kao džokeri.
            assertTrue(trazi(null, "AUD%1").isEmpty());
            assertTrue(trazi(null, "AUD_1").isEmpty());
        });
    }

    @Test
    void sobaBrisanjeIBezKorisnika() {
        uTransakciji(() -> {
            korisnikId = null;
            Long id = sobaService.kreiraj(new Soba(null, "AUD-2", 1, 1, TipSobe.ZENSKA, StatusSobe.AKTIVNA, null));
            sobaService.obrisi(id);
            List<AuditZapis> redovi = trazi(PodrucjeAudita.SOBA, "AUD-2");
            assertEquals(AkcijaAudita.BRISANJE, redovi.getFirst().akcija());
            assertEquals(null, redovi.getFirst().korisnik());
        });
    }

    private long skalar(String sql, Object... params) {
        return Long.parseLong(jedanTekst(sql, params));
    }

    private String jedanTekst(String sql, Object... params) {
        try {
            Connection c = tx.getConnection();
            try (PreparedStatement ps = c.prepareStatement(sql)) {
                for (int i = 0; i < params.length; i++) {
                    ps.setObject(i + 1, params[i]);
                }
                try (ResultSet rs = ps.executeQuery()) {
                    rs.next();
                    return rs.getString(1);
                }
            } finally {
                tx.release(c);
            }
        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String env(String key, String fallback) {
        String v = System.getenv(key);
        return v == null || v.isBlank() ? fallback : v;
    }
}
