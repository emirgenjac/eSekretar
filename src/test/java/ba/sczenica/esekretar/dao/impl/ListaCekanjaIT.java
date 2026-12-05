package ba.sczenica.esekretar.dao.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;
import static org.junit.jupiter.api.Assumptions.abort;

import ba.sczenica.esekretar.model.ListaCekanja;
import ba.sczenica.esekretar.model.Prijava;
import ba.sczenica.esekretar.model.PrijavaStatusHistorija;
import ba.sczenica.esekretar.model.RedListeCekanja;
import ba.sczenica.esekretar.model.Soba;
import ba.sczenica.esekretar.model.Spol;
import ba.sczenica.esekretar.model.StatusPrijave;
import ba.sczenica.esekretar.model.StatusSobe;
import ba.sczenica.esekretar.model.Student;
import ba.sczenica.esekretar.model.TipSobe;
import ba.sczenica.esekretar.service.ListaCekanjaService;
import ba.sczenica.esekretar.service.NedozvoljenPrelazStatusaException;
import ba.sczenica.esekretar.service.PoslovnoPraviloException;
import ba.sczenica.esekretar.service.PrijavaService;
import ba.sczenica.esekretar.service.SmjestajService;
import ba.sczenica.esekretar.service.SobaService;
import ba.sczenica.esekretar.service.StudentService;
import ba.sczenica.esekretar.util.TransactionManager;
import com.zaxxer.hikari.HikariDataSource;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * M-03 nad pravim MySQL-om: upit liste čekanja, primi, odbij i povrat pri neuspjelom zaduženju.
 * Kao SmjestajDaoIT: bez baze na 3307 se lokalno preskače, a u CI-ju (DB_URL) mora proći.
 */
class ListaCekanjaIT {

    private static final String DEFAULT_URL =
            "jdbc:mysql://127.0.0.1:3307/esekretar?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Europe/Sarajevo";

    /** Baca se na kraju testa da TransactionManager uradi rollback. */
    private static final class Ponisti extends RuntimeException {
    }

    private static HikariDataSource ds;

    private TransactionManager tx;
    private JdbcSobaDao sobaDao;
    private JdbcAkademskaGodinaDao godinaDao;
    private StudentService studentService;
    private PrijavaService prijavaService;
    private SmjestajService smjestajService;
    private ListaCekanjaService listaService;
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
        listaService = new ListaCekanjaService(new JdbcListaCekanjaDao(tx), prijavaService, smjestajService,
                new SobaService(sobaDao, tx), tx);
    }

    private void postaviAg() {
        agId = godinaDao.findAll().stream().filter(g -> g.getNaziv().equals("2026/2027")).findFirst()
                .orElseThrow().getId();
    }

    private void uTransakciji(Runnable test) {
        assertThrows(Ponisti.class, () -> tx.inTransaction(() -> {
            postaviAg();
            test.run();
            throw new Ponisti();
        }));
    }

    private long soba(String broj, int kapacitet, TipSobe tip) {
        return sobaDao.insert(new Soba(null, broj, 9, kapacitet, tip, StatusSobe.AKTIVNA, null));
    }

    private long prijava(String jmbg, String prezime, Spol spol, String bodovi, LocalDate datumPrijave) {
        Student s = new Student();
        s.setPrezime(prezime);
        s.setIme("Test");
        s.setImeRoditelja("Roditelj");
        s.setSpol(spol);
        s.setJmbg(jmbg);
        long studentId = studentService.kreiraj(s);
        Prijava p = new Prijava();
        p.setStudentId(studentId);
        p.setAkademskaGodinaId(agId);
        p.setFakultet("Pravni fakultet");
        p.setGodinaStudijaCiklus("II");
        p.setDatumPrijave(datumPrijave);
        p.setBrojKartice("1100");
        p.setBodovi(bodovi == null ? null : new BigDecimal(bodovi));
        return prijavaService.kreiraj(p);
    }

    private long naListi(String jmbg, String prezime, Spol spol, String bodovi, LocalDate datum) {
        long id = prijava(jmbg, prezime, spol, bodovi, datum);
        prijavaService.staviNaListuCekanja(id);
        return id;
    }

    private static List<Long> nasi(List<RedListeCekanja> redovi, List<Long> ids) {
        return redovi.stream().map(RedListeCekanja::prijavaId).filter(ids::contains).toList();
    }

    @Test
    void listaRangPrimiIOdbij() {
        uTransakciji(() -> {
            long soba = soba("IT40", 3, TipSobe.ZENSKA);
            long a = naListi("9900004000001", "Itlistaa", Spol.Z, "44.25", LocalDate.of(2026, 9, 8));
            long b = naListi("9900004000002", "Itlistab", Spol.Z, "48.50", LocalDate.of(2026, 9, 2));
            long c = naListi("9900004000003", "Itlistac", Spol.M, "44.25", LocalDate.of(2026, 9, 1));
            long d = naListi("9900004000004", "Itlistad", Spol.M, null, LocalDate.of(2026, 9, 1));
            long prijavljen = prijava("9900004000005", "Itprijavljen", Spol.M, "99", LocalDate.of(2026, 9, 1));
            List<Long> ids = List.of(a, b, c, d, prijavljen);

            assertEquals(List.of(b, c, a, d), nasi(listaService.getLista(agId).naListi(), ids));

            listaService.izmijeniBodove(a, new BigDecimal("50"));
            assertEquals(List.of(a, b, c, d), nasi(listaService.getLista(agId).naListi(), ids));

            listaService.primi(a, soba, LocalDate.of(2026, 11, 18), "2745", "nakon razduženja");
            listaService.odbij(c, "nepotpuna dokumentacija");

            ListaCekanja l = listaService.getLista(agId);
            assertEquals(List.of(b, d), nasi(l.naListi(), ids));
            assertEquals(List.of(a), nasi(l.primljeniNaknadno(), ids));
            assertEquals(List.of(c), nasi(l.odbijeni(), ids));

            RedListeCekanja primljen = l.primljeniNaknadno().stream().filter(r -> r.prijavaId() == a)
                    .findFirst().orElseThrow();
            assertEquals("IT40", primljen.soba());
            assertEquals(StatusPrijave.PRIMLJEN, primljen.status());
            assertNotNull(primljen.promjenaStatusa());
            RedListeCekanja odbijen = l.odbijeni().stream().filter(r -> r.prijavaId() == c).findFirst()
                    .orElseThrow();
            assertEquals("nepotpuna dokumentacija", odbijen.razlogOdbijanja());
            assertNull(odbijen.soba());

            Prijava pa = prijavaService.getPrijava(a);
            assertTrue(pa.isPrimljenNaknadno());
            assertEquals("2745", pa.getBrojKartice());
            assertEquals(new BigDecimal("50.00"), pa.getBodovi());
            List<PrijavaStatusHistorija> h = prijavaService.getHistorija(a);
            assertEquals(List.of(StatusPrijave.PRIJAVLJEN, StatusPrijave.LISTA_CEKANJA, StatusPrijave.PRIMLJEN),
                    h.stream().map(PrijavaStatusHistorija::getNoviStatus).toList());
            assertEquals("bodovi 44,25", h.get(1).getNapomena());
            assertEquals("Primljen naknadno sa liste čekanja, soba IT40", h.get(2).getNapomena());
            assertEquals("nakon razduženja", smjestajService.getAktivni(a).orElseThrow().getNapomena());
            assertEquals("nepotpuna dokumentacija", prijavaService.getPrijava(c).getRazlogOdbijanja());

            // Odbijen -> primljen nije dozvoljen (D-03).
            assertThrows(PoslovnoPraviloException.class,
                    () -> listaService.primi(c, soba, LocalDate.of(2026, 11, 18), null, null));
            assertThrows(NedozvoljenPrelazStatusaException.class, () -> listaService.odbij(a, "kasno"));
        });
    }

    /** NFR-05: ako zaduženje ne uspije (puna soba), student ostaje na listi bez traga prijema. */
    @Test
    void neuspjeloZaduzenjeOstavljaStudentaNaListi() {
        long[] sobe = new long[1];
        List<Long> prijave = new ArrayList<>();
        try {
            tx.inTransaction(() -> {
                postaviAg();
                sobe[0] = soba("IT94", 1, TipSobe.ZENSKA);
                long stanarka = prijava("9900004000011", "Itstanarka", Spol.Z, null, LocalDate.of(2026, 9, 1));
                prijave.add(stanarka);
                smjestajService.zaduzi(stanarka, sobe[0], LocalDate.of(2026, 10, 1));
                prijave.add(naListi("9900004000012", "Itcekam", Spol.Z, "40", LocalDate.of(2026, 9, 1)));
            });
            long cekam = prijave.get(1);

            PoslovnoPraviloException e = assertThrows(PoslovnoPraviloException.class,
                    () -> listaService.primi(cekam, sobe[0], LocalDate.of(2026, 11, 18), null, null));
            assertTrue(e.getMessage().contains("puna"), e.getMessage());

            Prijava p = prijavaService.getPrijava(cekam);
            assertEquals(StatusPrijave.LISTA_CEKANJA, p.getStatus());
            assertFalse(p.isPrimljenNaknadno());
            assertEquals(2, prijavaService.getHistorija(cekam).size());
            assertTrue(smjestajService.getAktivni(cekam).isEmpty());
        } finally {
            obrisi(prijave, sobe[0]);
        }
    }

    private void obrisi(List<Long> prijave, long soba) {
        tx.inTransaction(() -> {
            for (Long id : prijave) {
                Long studentId = prijavaService.getPrijava(id).getStudentId();
                izvrsi("DELETE FROM smjestaj WHERE prijava_id = ?", id);
                izvrsi("DELETE FROM prijava_status_historija WHERE prijava_id = ?", id);
                izvrsi("DELETE FROM prijava WHERE id = ?", id);
                studentService.obrisi(studentId);
            }
            if (soba != 0) {
                sobaDao.delete(soba);
            }
        });
    }

    private void izvrsi(String sql, Object... params) {
        try {
            Connection c = tx.getConnection();
            try (var ps = c.prepareStatement(sql)) {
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

    private static String env(String kljuc, String podrazumijevano) {
        String v = System.getenv(kljuc);
        return v == null || v.isBlank() ? podrazumijevano : v;
    }
}
