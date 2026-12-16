package ba.sczenica.esekretar.dao.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;
import static org.junit.jupiter.api.Assumptions.abort;

import ba.sczenica.esekretar.model.KarticaUplata;
import ba.sczenica.esekretar.model.ObuhvatIzvjestaja;
import ba.sczenica.esekretar.model.Prijava;
import ba.sczenica.esekretar.model.PrijavaStatusHistorija;
import ba.sczenica.esekretar.model.RazlogRazduzenja;
import ba.sczenica.esekretar.model.RedListeCekanja;
import ba.sczenica.esekretar.model.Soba;
import ba.sczenica.esekretar.model.Spol;
import ba.sczenica.esekretar.model.StatusPrijave;
import ba.sczenica.esekretar.model.StatusSobe;
import ba.sczenica.esekretar.model.Student;
import ba.sczenica.esekretar.model.TipSobe;
import ba.sczenica.esekretar.model.VrstaIzvjestaja;
import ba.sczenica.esekretar.report.TableData;
import ba.sczenica.esekretar.service.Audit;
import ba.sczenica.esekretar.service.CijenaService;
import ba.sczenica.esekretar.service.IzvjestajService;
import ba.sczenica.esekretar.service.ListaCekanjaService;
import ba.sczenica.esekretar.service.NotifikacijaService;
import ba.sczenica.esekretar.service.PostavkeService;
import ba.sczenica.esekretar.service.PrijavaService;
import ba.sczenica.esekretar.service.Session;
import ba.sczenica.esekretar.service.SmjestajService;
import ba.sczenica.esekretar.service.SobaService;
import ba.sczenica.esekretar.service.StudentService;
import ba.sczenica.esekretar.service.UplataService;
import ba.sczenica.esekretar.util.TransactionManager;
import com.zaxxer.hikari.HikariDataSource;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Z-01 integracija modula: jedan student prođe cijeli tok kroz module koje su pravili različiti članovi tima
 * (M-01 studenti, M-03 lista čekanja, N-02 sobe, N-03 smještaj, N-04 uplate, N-05 izvještaji), sve nad istom
 * bazom i istim servisima kao u aplikaciji. Provjerava da moduli vide iste podatke.
 *
 * <p>Radi u transakciji koja se na kraju poništi. Bez baze na 3307 lokalno se preskače, u CI-ju (DB_URL) mora proći.
 */
class IntegracijaModulaIT {

    private static final String DEFAULT_URL =
            "jdbc:mysql://127.0.0.1:3307/esekretar?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Europe/Sarajevo";
    private static final LocalDate DANAS = LocalDate.of(2026, 11, 18);
    private static final BigDecimal UPLATA = new BigDecimal("165.00");

    private static final class Ponisti extends RuntimeException {
    }

    private static HikariDataSource ds;

    private TransactionManager tx;
    private JdbcSobaDao sobaDao;
    private JdbcAkademskaGodinaDao godinaDao;
    private StudentService studentService;
    private PrijavaService prijavaService;
    private SobaService sobaService;
    private SmjestajService smjestajService;
    private ListaCekanjaService listaService;
    private CijenaService cijenaService;
    private UplataService uplataService;
    private IzvjestajService izvjestajService;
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
        Clock sat = Clock.fixed(DANAS.atStartOfDay(ZoneId.systemDefault()).toInstant(), ZoneId.systemDefault());
        sobaDao = new JdbcSobaDao(tx);
        godinaDao = new JdbcAkademskaGodinaDao(tx);
        studentService = new StudentService(new JdbcStudentDao(tx), new JdbcStudentPregledDao(tx),
                new JdbcFotografijaDao(tx), new JdbcSifarnikDao(tx), tx);
        prijavaService = new PrijavaService(new JdbcPrijavaDao(tx), new JdbcPrijavaStatusHistorijaDao(tx), tx,
                () -> null);
        sobaService = new SobaService(sobaDao, tx);
        smjestajService = new SmjestajService(new JdbcSmjestajDao(tx), sobaDao, godinaDao, prijavaService, tx,
                () -> null, Audit.NISTA, sat);
        listaService = new ListaCekanjaService(new JdbcListaCekanjaDao(tx), prijavaService, smjestajService,
                sobaService, tx);
        cijenaService = new CijenaService(new JdbcCijenaSmjestajaDao(tx), godinaDao, () -> null);
        uplataService = new UplataService(new JdbcUplataDao(tx), godinaDao, cijenaService, prijavaService, tx,
                () -> null, new NotifikacijaService(new JdbcNotifikacijaDao(tx)), sat);
        PostavkeService postavke = new PostavkeService(new JdbcPostavkeDao(tx), new JdbcKorisnikDao(tx),
                new Session());
        izvjestajService = new IzvjestajService(new JdbcIzvjestajDao(tx), godinaDao, sobaService, uplataService,
                postavke, sat);
    }

    private void uTransakciji(Runnable test) {
        assertThrows(Ponisti.class, () -> tx.inTransaction(() -> {
            agId = godinaDao.findAll().stream().filter(g -> g.getNaziv().equals("2026/2027")).findFirst()
                    .orElseThrow().getId();
            test.run();
            throw new Ponisti();
        }));
    }

    @Test
    void studentProlaziKrozListuSmjestajUplateIIzvjestaje() {
        uTransakciji(() -> {
            long soba1 = sobaDao.insert(new Soba(null, "IT50", 9, 2, TipSobe.ZENSKA, StatusSobe.AKTIVNA, null));
            long soba2 = sobaDao.insert(new Soba(null, "IT51", 9, 2, TipSobe.ZENSKA, StatusSobe.AKTIVNA, null));

            // M-01: student i prijava
            Student s = new Student();
            s.setPrezime("Itintegracija");
            s.setIme("Amra");
            s.setImeRoditelja("Senad");
            s.setSpol(Spol.Z);
            s.setJmbg("9900005000001");
            long studentId = studentService.kreiraj(s);
            Prijava p = new Prijava();
            p.setStudentId(studentId);
            p.setAkademskaGodinaId(agId);
            p.setFakultet("Pravni fakultet");
            p.setGodinaStudijaCiklus("I");
            p.setDatumPrijave(LocalDate.of(2026, 9, 3));
            p.setBodovi(new BigDecimal("47.25"));
            long prijava = prijavaService.kreiraj(p);
            String ime = "Itintegracija (Senad) Amra";

            // M-03: lista čekanja se vidi i u izvještaju N-05
            prijavaService.staviNaListuCekanja(prijava);
            assertTrue(sadrzi(izvjestaj(VrstaIzvjestaja.LISTA_CEKANJA, null), ime));
            assertFalse(sadrzi(izvjestaj(VrstaIzvjestaja.SMJESTENI, ObuhvatIzvjestaja.AKTIVNI), ime));

            // M-03 -> N-03: primi zadužuje sobu; N-02 popunjenost to vidi
            listaService.primi(prijava, soba1, LocalDate.of(2026, 10, 5), "2801", null);
            assertEquals(1, sobaService.getPopunjenost(soba1).orElseThrow().zauzeto());
            assertFalse(sadrzi(izvjestaj(VrstaIzvjestaja.LISTA_CEKANJA, null), ime));
            assertTrue(sadrzi(izvjestaj(VrstaIzvjestaja.SMJESTENI, ObuhvatIzvjestaja.AKTIVNI), ime));

            // N-04: uplata za X; stanje 18.11. (X završen, XI počeo)
            BigDecimal cijena = cijenaService.getCijena(agId);
            uplataService.evidentiraj(prijava, 10, UPLATA, LocalDate.of(2026, 10, 10));
            KarticaUplata k = kartica(prijava);
            assertEquals("IT50", k.soba());
            assertEquals(0, UPLATA.compareTo(k.uplaceno()));
            assertEquals(0, cijena.multiply(BigDecimal.valueOf(2)).subtract(UPLATA).compareTo(k.dug()),
                    "dug = započeti mjeseci (X, XI) x cijena AG - uplata");
            assertEquals(0, cijena.subtract(UPLATA).compareTo(k.dugDospjeli()),
                    "dospjeli dug = samo završen mjesec X");

            // N-03 premještaj u toku mjeseca ne duplira mjesec u obračunu
            BigDecimal obavezaPrije = k.obaveza();
            smjestajService.premjesti(prijava, soba2, LocalDate.of(2026, 11, 10));
            KarticaUplata poslije = kartica(prijava);
            assertEquals("IT51", poslije.soba());
            assertEquals(0, obavezaPrije.compareTo(poslije.obaveza()));
            assertEquals(0, sobaService.getPopunjenost(soba1).orElseThrow().zauzeto());
            assertEquals(1, sobaService.getPopunjenost(soba2).orElseThrow().zauzeto());

            // N-03 razduženje: ISELJEN; aktivni izvještaj ga više nema, "svi u AG" ga ima
            smjestajService.razduzi(prijava, DANAS, RazlogRazduzenja.ISELJENJE);
            assertEquals(StatusPrijave.ISELJEN, prijavaService.getPrijava(prijava).getStatus());
            assertEquals(0, sobaService.getPopunjenost(soba2).orElseThrow().zauzeto());
            assertFalse(sadrzi(izvjestaj(VrstaIzvjestaja.SMJESTENI, ObuhvatIzvjestaja.AKTIVNI), ime));
            assertTrue(sadrzi(izvjestaj(VrstaIzvjestaja.SMJESTENI, ObuhvatIzvjestaja.SVI), ime));

            // Lista čekanja i dalje pamti da je primljena naknadno; soba više nije aktivna
            RedListeCekanja red = listaService.getLista(agId).primljeniNaknadno().stream()
                    .filter(r -> r.prijavaId() == prijava).findFirst().orElseThrow();
            assertEquals(StatusPrijave.ISELJEN, red.status());
            assertNull(red.soba());

            // M-01 historija statusa ima cijeli put
            assertEquals(List.of(StatusPrijave.PRIJAVLJEN, StatusPrijave.LISTA_CEKANJA, StatusPrijave.PRIMLJEN,
                            StatusPrijave.ISELJEN),
                    prijavaService.getHistorija(prijava).stream().map(PrijavaStatusHistorija::getNoviStatus).toList());
            assertEquals("2801", prijavaService.getPrijava(prijava).getBrojKartice());
        });
    }

    private TableData izvjestaj(VrstaIzvjestaja vrsta, ObuhvatIzvjestaja obuhvat) {
        return izvjestajService.generisi(vrsta, agId, obuhvat);
    }

    private static boolean sadrzi(TableData t, String punoIme) {
        return t.redovi().stream().anyMatch(r -> r.celije().contains(punoIme));
    }

    private KarticaUplata kartica(long prijavaId) {
        return uplataService.getMatrica(agId).stream().filter(k -> k.prijavaId() == prijavaId).findFirst()
                .orElseThrow();
    }

    private static String env(String kljuc, String podrazumijevano) {
        String v = System.getenv(kljuc);
        return v == null || v.isBlank() ? podrazumijevano : v;
    }
}
