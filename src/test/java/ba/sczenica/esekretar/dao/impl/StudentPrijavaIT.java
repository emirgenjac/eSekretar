package ba.sczenica.esekretar.dao.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;
import static org.junit.jupiter.api.Assumptions.abort;

import ba.sczenica.esekretar.model.Prijava;
import ba.sczenica.esekretar.model.PrijavaStatusHistorija;
import ba.sczenica.esekretar.model.Spol;
import ba.sczenica.esekretar.model.StatusPrijave;
import ba.sczenica.esekretar.model.Student;
import ba.sczenica.esekretar.model.StudentPregledRed;
import ba.sczenica.esekretar.model.TelefonRoditelja;
import ba.sczenica.esekretar.service.PoslovnoPraviloException;
import ba.sczenica.esekretar.service.PrijavaService;
import ba.sczenica.esekretar.service.StudentService;
import ba.sczenica.esekretar.service.ValidacijaException;
import ba.sczenica.esekretar.util.TransactionManager;
import com.zaxxer.hikari.HikariDataSource;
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
 * M-01 i M-02 nad pravim MySQL-om (TC-FR05-02, -06, -07, TC-FR06-02, -03, TC-FR11-01, -02, TC-FR14-03). Svaki test radi u jednoj transakciji
 * koja se na kraju poništi, pa razvojna baza ostaje kakva je bila. CI postavlja DB_URL i tada je pad
 * obavezan; lokalno, bez Docker baze na 3307, test se preskače (kao FlywaySmokeIT).
 */
class StudentPrijavaIT {

    private static final String DEFAULT_URL =
            "jdbc:mysql://127.0.0.1:3307/esekretar?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Europe/Sarajevo";

    /** Baca se na kraju testa da TransactionManager uradi rollback. */
    private static final class Ponisti extends RuntimeException {
    }

    private static HikariDataSource ds;

    private TransactionManager tx;
    private JdbcStudentDao studentDao;
    private JdbcPrijavaDao prijavaDao;
    private JdbcStudentPregledDao pregledDao;
    private StudentService studentService;
    private PrijavaService prijavaService;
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
        studentDao = new JdbcStudentDao(tx);
        prijavaDao = new JdbcPrijavaDao(tx);
        pregledDao = new JdbcStudentPregledDao(tx);
        studentService = new StudentService(studentDao, pregledDao, new JdbcFotografijaDao(tx),
                new JdbcSifarnikDao(tx), tx);
        prijavaService = new PrijavaService(prijavaDao, new JdbcPrijavaStatusHistorijaDao(tx), tx, () -> null);
    }

    /** Izvrši test u transakciji i poništi sve što je upisao. */
    private void uTransakciji(Runnable test) {
        assertThrows(Ponisti.class, () -> tx.inTransaction(() -> {
            agId = skalar("SELECT id FROM akademska_godina WHERE naziv = '2026/2027'");
            test.run();
            throw new Ponisti();
        }));
    }

    private static Student student(String jmbg, String prezime) {
        Student s = new Student();
        s.setPrezime(prezime);
        s.setIme("Test");
        s.setImeRoditelja("Roditelj");
        s.setSpol(Spol.M);
        s.setJmbg(jmbg);
        s.setOpcina("Visoko");
        s.setTelefoniRoditelja(List.of(new TelefonRoditelja("otac", "061 111 222"),
                new TelefonRoditelja("majka", "061 333 444")));
        return s;
    }

    private Prijava prijava(long studentId, long godinaId, String ugovor) {
        Prijava p = new Prijava();
        p.setStudentId(studentId);
        p.setAkademskaGodinaId(godinaId);
        p.setFakultet("Fakultet za metalurgiju i materijale");
        p.setBrojUgovora(ugovor);
        p.setDatumPrijave(LocalDate.of(2026, 9, 9));
        p.setLjekarskoUvjerenje(true);
        return p;
    }

    @Test
    void studentSeSnimaSaSvimPoljimaITelefonima() {
        uTransakciji(() -> {
            Long id = studentService.kreiraj(student("9900001000001", "Itprovjera"));
            Student s = studentService.getStudent(id);
            assertEquals("Itprovjera (Roditelj) Test", s.getPunoIme());
            assertEquals("Visoko", s.getOpcina());
            assertEquals(List.of("061 111 222", "061 333 444"),
                    s.getTelefoniRoditelja().stream().map(TelefonRoditelja::getBroj).toList());
            assertTrue(studentService.getOpcine().contains("Visoko"));
        });
    }

    /** TC-FR05-02 */
    @Test
    void dupliJmbgOdbijenINemaNovogReda() {
        uTransakciji(() -> {
            studentService.kreiraj(student("9900001000002", "Prvi"));
            long prije = skalar("SELECT COUNT(*) FROM student");
            ValidacijaException e = assertThrows(ValidacijaException.class,
                    () -> studentService.kreiraj(student("9900001000002", "Drugi")));
            assertTrue(e.getGreske().get("jmbg").startsWith("Student s ovim JMBG-om već postoji"));
            assertEquals(prije, skalar("SELECT COUNT(*) FROM student"));
        });
    }

    /** TC-FR06-02 i TC-FR06-03, s historijom prvog statusa. */
    @Test
    void jednaPrijavaPoAgIUgovorJedinstvenSamoUAg() {
        uTransakciji(() -> {
            long a = studentService.kreiraj(student("9900001000003", "Prvi"));
            long b = studentService.kreiraj(student("9900001000004", "Drugi"));
            long prijavaA = prijavaService.kreiraj(prijava(a, agId, "IT-820-312/26"));

            List<PrijavaStatusHistorija> h = prijavaService.getHistorija(prijavaA);
            assertEquals(1, h.size());
            assertEquals(StatusPrijave.PRIJAVLJEN, h.getFirst().getNoviStatus());

            assertThrows(PoslovnoPraviloException.class,
                    () -> prijavaService.kreiraj(prijava(a, agId, "IT-drugi")));
            assertThrows(ValidacijaException.class,
                    () -> prijavaService.kreiraj(prijava(b, agId, "IT-820-312/26")));

            update("INSERT INTO akademska_godina (naziv, datum_od, datum_do) VALUES ('2090/2091', "
                    + "'2090-10-01', '2091-07-15')");
            long drugaAg = skalar("SELECT id FROM akademska_godina WHERE naziv = '2090/2091'");
            prijavaService.kreiraj(prijava(b, drugaAg, "IT-820-312/26"));
            assertEquals(List.of("2090/2091"),
                    prijavaService.getPrijaveStudenta(b).stream().map(Prijava::getNazivGodine).toList());
        });
    }

    @Test
    void statusIHistorijaUIstojTransakciji() {
        uTransakciji(() -> {
            long a = studentService.kreiraj(student("9900001000005", "Status"));
            long p = prijavaService.kreiraj(prijava(a, agId, null));
            prijavaService.promijeniStatus(p, StatusPrijave.LISTA_CEKANJA, "bodovi 40");
            prijavaService.promijeniStatus(p, StatusPrijave.ODBIJEN, "nema mjesta");
            assertThrows(PoslovnoPraviloException.class,
                    () -> prijavaService.promijeniStatus(p, StatusPrijave.PRIMLJEN, null));
            assertEquals(StatusPrijave.ODBIJEN, prijavaService.getPrijava(p).getStatus());
            assertEquals(List.of(StatusPrijave.PRIJAVLJEN, StatusPrijave.LISTA_CEKANJA, StatusPrijave.ODBIJEN),
                    prijavaService.getHistorija(p).stream().map(PrijavaStatusHistorija::getNoviStatus).toList());
        });
    }

    /** TC-FR05-07 */
    @Test
    void studentSaSmjestajemSeNeBriseABezNjegaSeBriseSPrijavama() {
        uTransakciji(() -> {
            long a = studentService.kreiraj(student("9900001000006", "Smjesten"));
            long b = studentService.kreiraj(student("9900001000007", "Nesmjesten"));
            long prijavaA = prijavaService.kreiraj(prijava(a, agId, null));
            long prijavaB = prijavaService.kreiraj(prijava(b, agId, null));
            long soba = skalar("SELECT id FROM soba WHERE broj = '1'");
            update("INSERT INTO smjestaj (prijava_id, soba_id, datum_zaduzenja) VALUES (?, ?, '2026-10-01')",
                    prijavaA, soba);

            assertThrows(PoslovnoPraviloException.class, () -> studentService.obrisi(a));
            studentService.obrisi(b);

            assertEquals(1, skalar("SELECT COUNT(*) FROM student WHERE id = ?", a));
            assertEquals(0, skalar("SELECT COUNT(*) FROM student WHERE id = ?", b));
            assertEquals(0, skalar("SELECT COUNT(*) FROM prijava WHERE id = ?", prijavaB));
        });
    }

    /** TC-FR05-06 i TC-NFR04-01: lista ne čita sliku i 300 redova se učita ispod 1 s. */
    @Test
    void listaBezCitanjaFotografijeIBrza() {
        assertFalse(JdbcStudentPregledDao.SQL.contains("slika"), "lista ne smije čitati student_fotografija.slika");
        uTransakciji(() -> {
            for (int i = 0; i < 300; i++) {
                long id = studentDao.insert(student(String.format("98%011d", i), "Masovni" + i));
                prijavaDao.insert(prijava(id, agId, null));
                update("INSERT INTO student_fotografija (student_id, slika) VALUES (?, ?)", id, new byte[20_000]);
            }
            long start = System.nanoTime();
            List<StudentPregledRed> lista = studentService.getPregled(agId);
            long ms = (System.nanoTime() - start) / 1_000_000;

            List<StudentPregledRed> masovni = lista.stream().filter(r -> r.prezime().startsWith("Masovni")).toList();
            assertEquals(300, masovni.size());
            assertTrue(masovni.stream().allMatch(r -> r.imaFotografiju() && r.imaPrijavu()
                    && r.status() == StatusPrijave.PRIJAVLJEN));
            assertTrue(ms < 1000, "lista od 300+ studenata: " + ms + " ms");
        });
    }

    private static Student strani(String pasos, String prezime) {
        Student s = new Student();
        s.setPrezime(prezime);
        s.setIme("Elif");
        s.setSpol(Spol.Z);
        s.setStrani(true);
        s.setDrzava("Turska");
        s.setBrojPasosa(pasos);
        s.setProgramRazmjene("Erasmus+");
        s.setBoravakOd(LocalDate.of(2026, 10, 1));
        s.setBoravakDo(LocalDate.of(2027, 2, 28));
        return s;
    }

    private static List<Long> idovi(List<StudentPregledRed> redovi) {
        return redovi.stream().map(StudentPregledRed::studentId).toList();
    }

    /** TC-FR11-01 (DAO dio): strani student bez JMBG-a, sva polja FR-11 se vrate iz baze. */
    @Test
    void straniStudentSeSnimaBezJmbga() {
        uTransakciji(() -> {
            Long id = studentService.kreiraj(strani("ITP998801", "Itstrana"));
            Student s = studentDao.findById(id).orElseThrow();
            assertTrue(s.isStrani());
            assertEquals(null, s.getJmbg());
            assertEquals("Turska", s.getDrzava());
            assertEquals("ITP998801", s.getBrojPasosa());
            assertEquals("Erasmus+", s.getProgramRazmjene());
            assertEquals(LocalDate.of(2026, 10, 1), s.getBoravakOd());
            assertEquals(LocalDate.of(2027, 2, 28), s.getBoravakDo());
        });
    }

    /** TC-FR11-02: servis odbije dupli pasoš, a i baza ga odbije (uk_student_broj_pasosa) ako servis zaobiđeš. */
    @Test
    void dupliPasosOdbijen() {
        uTransakciji(() -> {
            studentService.kreiraj(strani("ITP998802", "Prva"));
            ValidacijaException e = assertThrows(ValidacijaException.class,
                    () -> studentService.kreiraj(strani("ITP998802", "Druga")));
            assertTrue(e.getGreske().containsKey("brojPasosa"));
            assertThrows(IllegalStateException.class, () -> studentDao.insert(strani("ITP998802", "Treca")));
        });
    }

    /** FR-14 / TC-FR11-04: pretraga bez kvačica, po pasošu, ugovoru i s više riječi. */
    @Test
    void globalnaPretraga() {
        uTransakciji(() -> {
            long domaci = studentService.kreiraj(student("9900001000008", "Itkovačević"));
            prijavaService.kreiraj(prijava(domaci, agId, "IT-PRETRAGA-77/26"));
            long strani = studentService.kreiraj(strani("ITP998803", "Ityılmaz"));

            assertEquals(List.of(domaci), idovi(pregledDao.pretrazi("itkovacevic", agId, 30)));
            assertEquals(List.of(domaci), idovi(pregledDao.pretrazi("ITKOVAČEVIĆ test", agId, 30)));
            assertEquals(List.of(domaci), idovi(pregledDao.pretrazi("pretraga-77", agId, 30)));
            assertEquals(List.of(strani), idovi(pregledDao.pretrazi("itp998803", agId, 30)));
            assertTrue(pregledDao.pretrazi("itkovacevic visoko-nepostoji", agId, 30).isEmpty());

            // Ugovor pripada AG 2026/2027, pa ga pretraga za drugu godinu ne nađe.
            update("INSERT INTO akademska_godina (naziv, datum_od, datum_do) VALUES ('2090/2091', "
                    + "'2090-10-01', '2091-07-15')");
            long drugaAg = skalar("SELECT id FROM akademska_godina WHERE naziv = '2090/2091'");
            assertTrue(pregledDao.pretrazi("pretraga-77", drugaAg, 30).isEmpty());
        });
    }

    /** TC-FR14-03: % _ i apostrof se traže doslovno, bez greške i bez vraćanja svih redova. */
    @Test
    void posebniZnakoviUPretrazi() {
        uTransakciji(() -> {
            long obrien = studentService.kreiraj(student("9900001000009", "O'Brien"));
            studentService.kreiraj(student("9900001000010", "Itdrugi"));

            assertEquals(List.of(obrien), idovi(pregledDao.pretrazi("O'Brien", agId, 30)));
            assertTrue(pregledDao.pretrazi("50%", agId, 30).isEmpty());
            assertTrue(pregledDao.pretrazi("_", agId, 30).isEmpty());
            assertTrue(pregledDao.pretrazi("%", agId, 30).isEmpty());
            assertEquals(1, pregledDao.pretrazi("test", agId, 1).size());
        });
    }

    private long skalar(String sql, Object... params) {
        try {
            Connection c = tx.getConnection();
            try (PreparedStatement ps = c.prepareStatement(sql)) {
                for (int i = 0; i < params.length; i++) {
                    ps.setObject(i + 1, params[i]);
                }
                try (ResultSet rs = ps.executeQuery()) {
                    rs.next();
                    return rs.getLong(1);
                }
            } finally {
                tx.release(c);
            }
        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }

    private void update(String sql, Object... params) {
        try {
            Connection c = tx.getConnection();
            try (PreparedStatement ps = c.prepareStatement(sql)) {
                for (int i = 0; i < params.length; i++) {
                    ps.setObject(i + 1, params[i]);
                }
                ps.executeUpdate();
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
