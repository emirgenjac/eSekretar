package ba.sczenica.esekretar.dao.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;
import static org.junit.jupiter.api.Assumptions.abort;

import ba.sczenica.esekretar.model.KandidatZaSmjestaj;
import ba.sczenica.esekretar.model.Prijava;
import ba.sczenica.esekretar.model.PrijavaStatusHistorija;
import ba.sczenica.esekretar.model.RazlogRazduzenja;
import ba.sczenica.esekretar.model.Smjestaj;
import ba.sczenica.esekretar.model.Soba;
import ba.sczenica.esekretar.model.Spol;
import ba.sczenica.esekretar.model.StanarSobe;
import ba.sczenica.esekretar.model.StatusPrijave;
import ba.sczenica.esekretar.model.StatusSobe;
import ba.sczenica.esekretar.model.Student;
import ba.sczenica.esekretar.model.TelefonRoditelja;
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
 * N-03 nad pravim MySQL-om (TC-FR08-01, TC-FR09-03, -04, -05). Svaki test radi u transakciji koja se
 * na kraju poništi, pa razvojna baza ostaje kakva je bila. CI postavlja DB_URL i tada je pad obavezan;
 * lokalno, bez Docker baze na 3307, test se preskače (kao StudentPrijavaIT).
 */
class SmjestajDaoIT {

    private static final String DEFAULT_URL =
            "jdbc:mysql://127.0.0.1:3307/esekretar?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Europe/Sarajevo";

    /** Baca se na kraju testa da TransactionManager uradi rollback. */
    private static final class Ponisti extends RuntimeException {
    }

    /** Test double za TC-FR09-05: upis novog smještaja pukne usred premještaja. */
    private static final class PuknutiDao extends JdbcSmjestajDao {
        PuknutiDao(TransactionManager tx) {
            super(tx);
        }

        @Override
        public Long insert(Smjestaj s) {
            throw new IllegalStateException("Simulirana greška baze");
        }
    }

    private static HikariDataSource ds;

    private TransactionManager tx;
    private JdbcSmjestajDao smjestajDao;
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
        smjestajDao = new JdbcSmjestajDao(tx);
        sobaDao = new JdbcSobaDao(tx);
        godinaDao = new JdbcAkademskaGodinaDao(tx);
        studentService = new StudentService(new JdbcStudentDao(tx), new JdbcStudentPregledDao(tx),
                new JdbcFotografijaDao(tx), new JdbcSifarnikDao(tx), tx);
        prijavaService = new PrijavaService(new JdbcPrijavaDao(tx), new JdbcPrijavaStatusHistorijaDao(tx), tx,
                () -> null);
        smjestajService = servis(smjestajDao);
    }

    private SmjestajService servis(JdbcSmjestajDao dao) {
        return new SmjestajService(dao, sobaDao, godinaDao, prijavaService, tx, () -> null);
    }

    /** Izvrši test u transakciji i poništi sve što je upisao. */
    private void uTransakciji(Runnable test) {
        assertThrows(Ponisti.class, () -> tx.inTransaction(() -> {
            agId = godinaDao.findAll().stream().filter(g -> g.getNaziv().equals("2026/2027")).findFirst()
                    .orElseThrow().getId();
            test.run();
            throw new Ponisti();
        }));
    }

    private long soba(String broj, int kapacitet, TipSobe tip) {
        return sobaDao.insert(new Soba(null, broj, 9, kapacitet, tip, StatusSobe.AKTIVNA, null));
    }

    private long prijava(String jmbg, String prezime, Spol spol) {
        Student s = new Student();
        s.setPrezime(prezime);
        s.setIme("Test");
        s.setImeRoditelja("Roditelj");
        s.setSpol(spol);
        s.setJmbg(jmbg);
        s.setOpcina("Visoko");
        s.setTelefoniRoditelja(List.of(new TelefonRoditelja("otac", "061 111 222")));
        long studentId = studentService.kreiraj(s);
        Prijava p = new Prijava();
        p.setStudentId(studentId);
        p.setAkademskaGodinaId(agId);
        p.setFakultet("Ekonomski fakultet");
        p.setGodinaStudijaCiklus("I");
        p.setDatumPrijave(LocalDate.of(2026, 9, 9));
        return prijavaService.kreiraj(p);
    }

    /** TC-FR09-08 i TC-FR08-01: zaduženje mijenja status, razduženi se ne broji u popunjenost. */
    @Test
    void zaduzenjeIRazduzenjeMijenjajuStatusIPopunjenost() {
        uTransakciji(() -> {
            long soba = soba("IT19", 3, TipSobe.MUSKA);
            long a = prijava("9900003000001", "Itprvi", Spol.M);
            long b = prijava("9900003000002", "Itdrugi", Spol.M);
            long c = prijava("9900003000003", "Ittreci", Spol.M);

            smjestajService.zaduzi(a, soba, LocalDate.of(2026, 10, 1), "2691", "napomena");
            smjestajService.zaduzi(b, soba, LocalDate.of(2026, 10, 5));
            smjestajService.zaduzi(c, soba, LocalDate.of(2026, 10, 5));
            smjestajService.razduzi(c, LocalDate.of(2026, 11, 2), RazlogRazduzenja.ISELJENJE);

            assertEquals(2, sobaDao.findPopunjenost(soba).orElseThrow().zauzeto());
            assertEquals(2, smjestajDao.brojAktivnih(soba));
            assertEquals(StatusPrijave.PRIMLJEN, prijavaService.getPrijava(a).getStatus());
            assertEquals("2691", prijavaService.getPrijava(a).getBrojKartice());
            assertEquals(StatusPrijave.ISELJEN, prijavaService.getPrijava(c).getStatus());
            assertEquals(List.of(StatusPrijave.PRIJAVLJEN, StatusPrijave.PRIMLJEN, StatusPrijave.ISELJEN),
                    prijavaService.getHistorija(c).stream().map(PrijavaStatusHistorija::getNoviStatus).toList());

            Smjestaj s = smjestajDao.findAktivni(a).orElseThrow();
            assertEquals("napomena", s.getNapomena());
            assertEquals(LocalDate.of(2026, 10, 1), s.getDatumZaduzenja());
            assertTrue(smjestajDao.findAktivni(c).isEmpty());
            Smjestaj razduzen = smjestajDao.findByPrijava(c).getFirst();
            assertEquals(LocalDate.of(2026, 11, 2), razduzen.getDatumRazduzenja());
            assertEquals(RazlogRazduzenja.ISELJENJE, razduzen.getRazlogRazduzenja());

            assertEquals(List.of("Itdrugi", "Itprvi"),
                    sobaDao.findStanari(soba).stream().map(StanarSobe::prezime).sorted().toList());
            assertEquals(List.of("Ittreci"), sobaDao.findHistorija(soba).stream().map(StanarSobe::prezime).toList());
        });
    }

    /** TC-FR09-03 */
    @Test
    void bazaNeDozvoljavaDrugiAktivanSmjestaj() {
        uTransakciji(() -> {
            long soba = soba("IT20", 3, TipSobe.MUSKA);
            long a = prijava("9900003000011", "Itaktivni", Spol.M);
            smjestajDao.insert(new Smjestaj(a, soba, LocalDate.of(2026, 10, 1), null, null));

            IllegalStateException e = assertThrows(IllegalStateException.class,
                    () -> smjestajDao.insert(new Smjestaj(a, soba, LocalDate.of(2026, 10, 2), null, null)));
            assertTrue(e.getCause().getMessage().contains("uk_smjestaj_aktivan"), e.getCause().getMessage());
        });
    }

    /** TC-FR09-04 */
    @Test
    void premjestajZatvaraStaruIOtvaraNovuSobu() {
        uTransakciji(() -> {
            long stara = soba("IT19", 3, TipSobe.MUSKA);
            long nova = soba("IT12", 2, TipSobe.MUSKA);
            long a = prijava("9900003000021", "Itpremjesten", Spol.M);
            smjestajService.zaduzi(a, stara, LocalDate.of(2026, 10, 1));

            LocalDate dan = LocalDate.of(2026, 11, 18);
            smjestajService.premjesti(a, nova, dan);

            List<Smjestaj> h = smjestajDao.findByPrijava(a);
            assertEquals(2, h.size());
            assertEquals(stara, h.get(0).getSobaId());
            assertEquals(dan, h.get(0).getDatumRazduzenja());
            assertEquals(RazlogRazduzenja.PREMJESTAJ, h.get(0).getRazlogRazduzenja());
            assertEquals(nova, h.get(1).getSobaId());
            assertEquals(dan, h.get(1).getDatumZaduzenja());
            assertTrue(h.get(1).isAktivan());
            assertEquals(StatusPrijave.PRIMLJEN, prijavaService.getPrijava(a).getStatus());
            assertEquals("premješten → IT12", sobaDao.findHistorija(stara).getFirst().getRazlogPrikaz());
        });
    }

    /** TC-FR09-05 (NFR-05): greška usred premještaja vraća sve. */
    @Test
    void greskaUsredPremjestajaVracaSve() {
        long[] ids = new long[3];
        try {
            tx.inTransaction(() -> {
                agId = godinaDao.findAll().stream().filter(g -> g.getNaziv().equals("2026/2027")).findFirst()
                        .orElseThrow().getId();
                ids[0] = soba("IT91", 3, TipSobe.MUSKA);
                ids[1] = soba("IT92", 3, TipSobe.MUSKA);
                ids[2] = prijava("9900003000031", "Itrollback", Spol.M);
                smjestajService.zaduzi(ids[2], ids[0], LocalDate.of(2026, 10, 1));
            });
            SmjestajService puknuti = servis(new PuknutiDao(tx));

            assertThrows(IllegalStateException.class,
                    () -> puknuti.premjesti(ids[2], ids[1], LocalDate.of(2026, 11, 18)));

            Smjestaj aktivan = smjestajDao.findAktivni(ids[2]).orElseThrow();
            assertEquals(ids[0], aktivan.getSobaId());
            assertEquals(1, smjestajDao.findByPrijava(ids[2]).size());
        } finally {
            obrisiTrajnePodatke(ids);
        }
    }

    @Test
    void kandidatiSuSamoPrijavljeniIPrimljeniBezSmjestajaISpolaStanara() {
        uTransakciji(() -> {
            long soba = soba("IT30", 3, TipSobe.ZENSKA);
            long slobodna = prijava("9900003000041", "Itslobodna", Spol.Z);
            long zaduzena = prijava("9900003000042", "Itzaduzena", Spol.Z);
            long odbijena = prijava("9900003000043", "Itodbijena", Spol.Z);
            long cekanje = prijava("9900003000044", "Itcekanje", Spol.Z);
            long muski = prijava("9900003000045", "Itmuski", Spol.M);
            List<Long> uPraznu = smjestajService.getKandidati(agId, soba).stream()
                    .map(KandidatZaSmjestaj::prijavaId).toList();
            assertTrue(uPraznu.contains(muski), "prazna soba je za oba spola");
            assertTrue(uPraznu.contains(zaduzena));
            smjestajService.zaduzi(zaduzena, soba, LocalDate.of(2026, 10, 1));
            prijavaService.promijeniStatus(odbijena, StatusPrijave.ODBIJEN, null);
            prijavaService.promijeniStatus(cekanje, StatusPrijave.LISTA_CEKANJA, null);

            List<Long> kandidati = smjestajService.getKandidati(agId, soba).stream()
                    .map(KandidatZaSmjestaj::prijavaId).toList();

            assertTrue(kandidati.contains(slobodna));
            assertFalse(kandidati.contains(zaduzena));
            assertFalse(kandidati.contains(odbijena));
            assertFalse(kandidati.contains(cekanje));
            assertFalse(kandidati.contains(muski));
            KandidatZaSmjestaj k = smjestajService.getKandidati(agId, soba).stream()
                    .filter(x -> x.prijavaId() == slobodna).findFirst().orElseThrow();
            assertEquals("Itslobodna (Roditelj) Test — Ekonomski fakultet, I", k.getOpis());
        });
    }

    /** TC-FR09-05 mora vidjeti potvrđene podatke, pa ih na kraju sam briše. */
    private void obrisiTrajnePodatke(long[] ids) {
        tx.inTransaction(() -> {
            if (ids[2] != 0) {
                smjestajDao.findByPrijava(ids[2]).forEach(s -> smjestajDao.delete(s.getId()));
                Long studentId = prijavaService.getPrijava(ids[2]).getStudentId();
                izvrsi("DELETE FROM prijava_status_historija WHERE prijava_id = ?", ids[2]);
                izvrsi("DELETE FROM prijava WHERE id = ?", ids[2]);
                studentService.obrisi(studentId);
            }
            for (int i = 0; i < 2; i++) {
                if (ids[i] != 0) {
                    sobaDao.delete(ids[i]);
                }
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
