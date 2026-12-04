package ba.sczenica.esekretar.dao.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.fail;
import static org.junit.jupiter.api.Assumptions.abort;

import ba.sczenica.esekretar.model.IzvjestajRed;
import ba.sczenica.esekretar.model.Prijava;
import ba.sczenica.esekretar.model.Soba;
import ba.sczenica.esekretar.model.Spol;
import ba.sczenica.esekretar.model.StanjeSmjestaja;
import ba.sczenica.esekretar.model.StatusPrijave;
import ba.sczenica.esekretar.model.StatusSobe;
import ba.sczenica.esekretar.model.Student;
import ba.sczenica.esekretar.model.TipSobe;
import ba.sczenica.esekretar.service.PrijavaService;
import ba.sczenica.esekretar.service.SmjestajService;
import ba.sczenica.esekretar.service.StudentService;
import ba.sczenica.esekretar.util.TransactionManager;
import com.zaxxer.hikari.HikariDataSource;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * N-05 nad pravim MySQL-om: redoslijed po našoj abecedi radi baza (TC-FR15-07) i podaci za izvještaje dolaze
 * iz v_student_pregled. Test radi u transakciji koja se poništi. CI postavlja DB_URL; lokalno se bez baze preskače.
 */
class IzvjestajDaoIT {

    private static final String DEFAULT_URL =
            "jdbc:mysql://127.0.0.1:3307/esekretar?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Europe/Sarajevo";

    private static final class Ponisti extends RuntimeException {
    }

    private static HikariDataSource ds;

    private TransactionManager tx;
    private JdbcIzvjestajDao dao;
    private JdbcSobaDao sobaDao;
    private JdbcAkademskaGodinaDao godinaDao;
    private StudentService studentService;
    private PrijavaService prijavaService;
    private SmjestajService smjestajService;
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
        dao = new JdbcIzvjestajDao(tx);
        sobaDao = new JdbcSobaDao(tx);
        godinaDao = new JdbcAkademskaGodinaDao(tx);
        studentService = new StudentService(new JdbcStudentDao(tx), new JdbcStudentPregledDao(tx),
                new JdbcFotografijaDao(tx), new JdbcSifarnikDao(tx), tx);
        prijavaService = new PrijavaService(new JdbcPrijavaDao(tx), new JdbcPrijavaStatusHistorijaDao(tx), tx,
                () -> null);
        smjestajService = new SmjestajService(new JdbcSmjestajDao(tx), sobaDao, godinaDao, prijavaService, tx,
                () -> null);
    }

    private void uTransakciji(Runnable test) {
        assertThrows(Ponisti.class, () -> tx.inTransaction(() -> {
            agId = godinaDao.findAll().stream().filter(g -> g.getNaziv().equals("2026/2027")).findFirst()
                    .orElseThrow().getId();
            test.run();
            throw new Ponisti();
        }));
    }

    private long prijava(String prezime, int broj) {
        Student s = new Student();
        s.setPrezime(prezime);
        s.setIme("Itizvjestaj");
        s.setImeRoditelja("Otac");
        s.setSpol(Spol.M);
        s.setJmbg(String.format("99000050%05d", broj));
        s.setOpcina("Zenica");
        s.setAdresa("Crkvice 1");
        long studentId = studentService.kreiraj(s);
        Prijava p = new Prijava();
        p.setStudentId(studentId);
        p.setAkademskaGodinaId(agId);
        p.setFakultet("Politehnički fakultet");
        p.setGodinaStudijaCiklus("I");
        p.setTrajanjeStudija(4);
        p.setGodinaUpisa(2026);
        p.setBrojUgovora("IT-IZV-" + broj);
        p.setDatumPrijave(LocalDate.of(2026, 9, 9));
        return prijavaService.kreiraj(p);
    }

    private List<IzvjestajRed> nasi() {
        return dao.findByGodina(agId).stream().filter(r -> "Itizvjestaj".equals(r.ime())).toList();
    }

    /** TC-FR15-07: Cerić, Čolić, Ćatić, Delić, Đulić, Spahić, Šehić, Zukić, Žilić. */
    @Test
    void redoslijedPoNasojAbecedi() {
        uTransakciji(() -> {
            List<String> unos = List.of("Ćatić", "Čolić", "Cerić", "Đulić", "Delić", "Šehić", "Spahić", "Žilić",
                    "Zukić");
            for (int i = 0; i < unos.size(); i++) {
                prijava(unos.get(i), i + 1);
            }
            assertEquals(List.of("Cerić", "Čolić", "Ćatić", "Delić", "Đulić", "Spahić", "Šehić", "Zukić", "Žilić"),
                    nasi().stream().map(IzvjestajRed::prezime).toList());
        });
    }

    @Test
    void poljaIzPogleda() {
        uTransakciji(() -> {
            long soba = sobaDao.insert(new Soba(null, "IZV1", 9, 2, TipSobe.MUSKA, StatusSobe.AKTIVNA, null));
            long smjesten = prijava("Itsmjesten", 20);
            long cekanje = prijava("Itcekanje", 21);
            smjestajService.zaduzi(smjesten, soba, LocalDate.of(2026, 10, 5));
            prijavaService.promijeniStatus(cekanje, StatusPrijave.LISTA_CEKANJA, null);

            List<IzvjestajRed> r = nasi();
            assertEquals(2, r.size());
            IzvjestajRed c = r.get(0);
            IzvjestajRed s = r.get(1);
            assertEquals(StanjeSmjestaja.BEZ_SMJESTAJA, c.stanje());
            assertEquals(StatusPrijave.LISTA_CEKANJA, c.status());
            assertEquals(StanjeSmjestaja.AKTIVAN, s.stanje());
            assertEquals("IZV1", s.soba());
            assertEquals(9, s.sprat());
            assertEquals(LocalDate.of(2026, 10, 5), s.datumZaduzenja());
            assertEquals(4, s.trajanjeStudija());
            assertEquals(2026, s.godinaUpisa());
            assertEquals("IT-IZV-20", s.brojUgovora());
            assertEquals("Crkvice 1", s.adresa());
            assertEquals("Itsmjesten (Otac) Itizvjestaj", s.punoIme());
        });
    }

    private static String env(String kljuc, String podrazumijevano) {
        String v = System.getenv(kljuc);
        return v == null || v.isBlank() ? podrazumijevano : v;
    }
}
