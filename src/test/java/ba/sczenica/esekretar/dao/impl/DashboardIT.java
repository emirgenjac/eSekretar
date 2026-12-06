package ba.sczenica.esekretar.dao.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;
import static org.junit.jupiter.api.Assumptions.abort;

import ba.sczenica.esekretar.model.AkademskaGodina;
import ba.sczenica.esekretar.model.DashboardPodaci;
import ba.sczenica.esekretar.model.PopunjenostSprata;
import ba.sczenica.esekretar.model.Prijava;
import ba.sczenica.esekretar.model.Soba;
import ba.sczenica.esekretar.model.Spol;
import ba.sczenica.esekretar.model.StatusPrijave;
import ba.sczenica.esekretar.model.StatusSobe;
import ba.sczenica.esekretar.model.Student;
import ba.sczenica.esekretar.model.StudentPregledRed;
import ba.sczenica.esekretar.model.TipSobe;
import ba.sczenica.esekretar.service.CijenaService;
import ba.sczenica.esekretar.service.DashboardService;
import ba.sczenica.esekretar.service.ListaCekanjaService;
import ba.sczenica.esekretar.service.NotifikacijaObjava;
import ba.sczenica.esekretar.service.NotifikacijaPravilaStudenata;
import ba.sczenica.esekretar.service.PrijavaService;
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
import java.util.HashMap;
import java.util.Map;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * M-05 nad pravim MySQL-om (TC-FR17-01, TC-FR17-04): dashboard i NOT pravila za studente vide ono što su
 * upisali drugi moduli, s istim brojevima kao ekrani Sobe i Lista čekanja.
 * Baza može imati demo podatke, pa test poredi stanje prije i poslije svojih upisa. Sve je u jednoj
 * transakciji koja se na kraju poništi. Bez baze na 3307 se lokalno preskače, a u CI-ju (DB_URL) mora proći.
 */
class DashboardIT {

    private static final String DEFAULT_URL =
            "jdbc:mysql://127.0.0.1:3307/esekretar?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Europe/Sarajevo";

    /** Test sprat, kao u ostalim IT testovima; sobe na njemu postoje samo unutar transakcije. */
    private static final int SPRAT = 9;

    private static final class Ponisti extends RuntimeException {
    }

    /** Pamti posljednju poruku po ključu, umjesto tabele notifikacija. */
    private static final class Obavijesti implements NotifikacijaObjava {
        final Map<String, String> aktivne = new HashMap<>();

        @Override
        public void objavi(String kljuc, String naslov, String poruka) {
            aktivne.put(kljuc, poruka);
        }

        @Override
        public void ukloni(String kljuc) {
            aktivne.remove(kljuc);
        }
    }

    private static HikariDataSource ds;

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

    @Test
    void dashboardIPravilaVideUpiseDrugihModula() {
        TransactionManager tx = new TransactionManager(ds);
        JdbcAkademskaGodinaDao godinaDao = new JdbcAkademskaGodinaDao(tx);
        assertThrows(Ponisti.class, () -> tx.inTransaction(() -> {
            AkademskaGodina ag = godinaDao.findAktivna().orElseThrow(() -> new AssertionError("Nema aktivne AG"));
            LocalDate zaduzenje = ag.getDatumOd().plusDays(5);
            LocalDate danas = ag.getDatumOd().plusDays(40);
            Clock sat = Clock.fixed(danas.atTime(10, 0).atZone(ZoneId.systemDefault()).toInstant(),
                    ZoneId.systemDefault());

            JdbcSobaDao sobaDao = new JdbcSobaDao(tx);
            StudentService studentService = new StudentService(new JdbcStudentDao(tx), new JdbcStudentPregledDao(tx),
                    new JdbcFotografijaDao(tx), new JdbcSifarnikDao(tx), tx);
            PrijavaService prijavaService = new PrijavaService(new JdbcPrijavaDao(tx),
                    new JdbcPrijavaStatusHistorijaDao(tx), tx, () -> null);
            SobaService sobaService = new SobaService(sobaDao, tx);
            SmjestajService smjestajService = new SmjestajService(new JdbcSmjestajDao(tx), sobaDao, godinaDao,
                    prijavaService, tx, () -> null);
            ListaCekanjaService listaService = new ListaCekanjaService(new JdbcListaCekanjaDao(tx), prijavaService,
                    smjestajService, sobaService, tx);
            Obavijesti obavijesti = new Obavijesti();
            UplataService uplataService = new UplataService(new JdbcUplataDao(tx), godinaDao,
                    new CijenaService(new JdbcCijenaSmjestajaDao(tx), godinaDao, () -> null, sat), prijavaService,
                    tx, () -> null, obavijesti, sat);
            DashboardService dashboard = new DashboardService(godinaDao, sobaService, listaService, uplataService,
                    studentService, sat);
            NotifikacijaPravilaStudenata pravila = new NotifikacijaPravilaStudenata(godinaDao, listaService,
                    studentService, obavijesti, sat);

            DashboardPodaci prije = dashboard.ucitaj().orElseThrow();
            assertTrue(prije.spratovi().stream().noneMatch(s -> s.sprat() == SPRAT),
                    "Sprat " + SPRAT + " je rezervisan za IT testove");

            // Dvije ženske sobe na test spratu: 2 + 2 mjesta.
            long soba1 = sobaDao.insert(new Soba(null, "IT60", SPRAT, 2, TipSobe.ZENSKA, StatusSobe.AKTIVNA, null));
            sobaDao.insert(new Soba(null, "IT61", SPRAT, 2, TipSobe.ZENSKA, StatusSobe.AKTIVNA, null));

            // Strana studentica: primljena sa liste, bez fotografije i ljekarskog, boravak ističe za 10 dana.
            Student strana = student("Itdashboard", "Elif", null);
            strana.setStrani(true);
            strana.setDrzava("Turska");
            strana.setBrojPasosa("ITU6000001");
            strana.setBoravakOd(ag.getDatumOd());
            strana.setBoravakDo(danas.plusDays(10));
            long stranaId = studentService.kreiraj(strana);
            long p1 = prijava(prijavaService, stranaId, ag.getId(), "45.00", false, true);
            prijavaService.staviNaListuCekanja(p1);
            listaService.primi(p1, soba1, zaduzenje, "2801", null);

            // Druga čeka na listi, a slobodnih ženskih mjesta ima.
            long domacaId = studentService.kreiraj(student("Itdashboardb", "Amra", "9900006000002"));
            long p2 = prijava(prijavaService, domacaId, ag.getId(), "41.00", true, true);
            prijavaService.staviNaListuCekanja(p2);

            StudentPregledRed red = studentService.getPregled(ag.getId()).stream()
                    .filter(r -> r.studentId() == stranaId).findFirst().orElseThrow();
            assertEquals(danas.plusDays(10), red.boravakDo());

            DashboardPodaci d = dashboard.ucitaj().orElseThrow();
            assertEquals(ag.getId(), d.godinaId());
            PopunjenostSprata sprat = d.spratovi().stream().filter(s -> s.sprat() == SPRAT).findFirst()
                    .orElseThrow();
            assertEquals(new PopunjenostSprata(SPRAT, 4, 1), sprat);
            assertEquals(prije.sobe().mjesta() + 4, d.sobe().mjesta());
            assertEquals(prije.sobe().slobodnoZenska() + 3, d.sobe().slobodnoZenska());
            assertEquals(prije.brojNaListi() + 1, d.brojNaListi());
            assertEquals(prije.naListi(Spol.Z) + 1, d.naListi(Spol.Z));
            assertEquals(prije.prijavePoStatusu().get(StatusPrijave.PRIMLJEN) + 1,
                    d.prijavePoStatusu().get(StatusPrijave.PRIMLJEN));
            assertEquals(prije.prijavePoStatusu().get(StatusPrijave.LISTA_CEKANJA) + 1,
                    d.prijavePoStatusu().get(StatusPrijave.LISTA_CEKANJA));
            assertEquals(prije.strani() + 1, d.strani());
            assertEquals(prije.straniBoravakIstice() + 1, d.straniBoravakIstice());
            if (d.cijenaUnesena()) {
                // Bila je u domu od prvog mjeseca, a ništa nije platila.
                assertTrue(d.dospjeliDug().compareTo(prije.dospjeliDug()) > 0);
                assertEquals(prije.duzniciDospjelo() + 1, d.duzniciDospjelo());
            }

            pravila.provjeri();
            String ime = "Itdashboard Elif";
            assertTrue(obavijesti.aktivne.get(NotifikacijaPravilaStudenata.BORAVAK).contains(ime));
            assertTrue(obavijesti.aktivne.get(NotifikacijaPravilaStudenata.BEZ_FOTOGRAFIJE).contains(ime));
            assertTrue(obavijesti.aktivne.get(NotifikacijaPravilaStudenata.UVJERENJA)
                    .contains(ime + " (ljekarsko)"));
            assertNotNull(obavijesti.aktivne.get(NotifikacijaPravilaStudenata.LISTA_CEKANJA));

            // Fotografija stigla: obavijest o fotografiji više ne spominje nju.
            studentService.snimiFotografiju(stranaId, SLIKA);
            pravila.provjeri();
            String foto = obavijesti.aktivne.get(NotifikacijaPravilaStudenata.BEZ_FOTOGRAFIJE);
            assertTrue(foto == null || !foto.contains(ime), foto);

            // Druga primljena: lista čekanja je prazna (za naše), slobodnih ženskih je manje.
            listaService.primi(p2, soba1, zaduzenje, "2802", null);
            DashboardPodaci poslije = dashboard.ucitaj().orElseThrow();
            assertEquals(prije.brojNaListi(), poslije.brojNaListi());
            assertNull(poslije.naListi().stream().filter(r -> r.prijavaId() == p2).findFirst().orElse(null));
            throw new Ponisti();
        }));
    }

    private static Student student(String prezime, String ime, String jmbg) {
        Student s = new Student();
        s.setPrezime(prezime);
        s.setIme(ime);
        s.setSpol(Spol.Z);
        s.setJmbg(jmbg);
        return s;
    }

    private static long prijava(PrijavaService prijavaService, long studentId, long agId, String bodovi,
                                boolean ljekarsko, boolean fakultetsko) {
        Prijava p = new Prijava();
        p.setStudentId(studentId);
        p.setAkademskaGodinaId(agId);
        p.setFakultet("Pravni fakultet");
        p.setGodinaStudijaCiklus("I");
        p.setDatumPrijave(LocalDate.of(2026, 9, 3));
        p.setBodovi(new BigDecimal(bodovi));
        p.setLjekarskoUvjerenje(ljekarsko);
        p.setFakultetskoUvjerenje(fakultetsko);
        return prijavaService.kreiraj(p);
    }

    /** Najmanji ispravan PNG (1×1). */
    private static final byte[] SLIKA = java.util.Base64.getDecoder().decode(
            "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mP8z8BQDwAEhQGAhKmMIQAAAABJRU5ErkJggg==");

    private static String env(String name, String fallback) {
        String v = System.getenv(name);
        return v == null || v.isBlank() ? fallback : v;
    }
}
