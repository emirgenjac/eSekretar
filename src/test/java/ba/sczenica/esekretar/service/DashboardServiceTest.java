package ba.sczenica.esekretar.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import ba.sczenica.esekretar.dao.AkademskaGodinaDao;
import ba.sczenica.esekretar.model.AkademskaGodina;
import ba.sczenica.esekretar.model.Boravak;
import ba.sczenica.esekretar.model.DashboardPodaci;
import ba.sczenica.esekretar.model.KarticaUplata;
import ba.sczenica.esekretar.model.ListaCekanja;
import ba.sczenica.esekretar.model.PopunjenostSobe;
import ba.sczenica.esekretar.model.PopunjenostSprata;
import ba.sczenica.esekretar.model.RedListeCekanja;
import ba.sczenica.esekretar.model.Soba;
import ba.sczenica.esekretar.model.Spol;
import ba.sczenica.esekretar.model.StatusPrijave;
import ba.sczenica.esekretar.model.StatusSobe;
import ba.sczenica.esekretar.model.TipSobe;
import ba.sczenica.esekretar.model.Uplata;
import ba.sczenica.esekretar.model.UplateMjeseca;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

/** M-05: brojke dashboarda (FR-17) iz soba, liste čekanja, uplata i studenata za aktivnu AG. */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class DashboardServiceTest {

    static final long AG = 3L;
    static final LocalDate DANAS = LocalDate.of(2026, 12, 6);
    static final ZoneId ZONA = ZoneId.of("Europe/Sarajevo");
    static final BigDecimal CIJENA = new BigDecimal("165.00");

    @Mock AkademskaGodinaDao godinaDao;
    @Mock SobaService sobaService;
    @Mock ListaCekanjaService listaCekanjaService;
    @Mock UplataService uplataService;
    @Mock StudentService studentService;

    AkademskaGodina ag;
    DashboardService servis;

    @BeforeEach
    void setUp() {
        ag = new AkademskaGodina("2026/2027", LocalDate.of(2026, 10, 1), LocalDate.of(2027, 7, 15));
        ag.setId(AG);
        ag.setAktivna(true);
        when(godinaDao.findAktivna()).thenReturn(Optional.of(ag));
        when(sobaService.getPopunjenost()).thenReturn(List.of());
        when(sobaService.getSazetak(any())).thenCallRealMethod();
        when(listaCekanjaService.getLista(AG)).thenReturn(new ListaCekanja(List.of(), List.of(), List.of()));
        when(uplataService.getMatrica(AG, DANAS)).thenReturn(List.of());
        when(studentService.getPregled(AG)).thenReturn(List.of());
        Clock sat = Clock.fixed(DANAS.atTime(9, 0).atZone(ZONA).toInstant(), ZONA);
        servis = new DashboardService(godinaDao, sobaService, listaCekanjaService, uplataService, studentService, sat);
    }

    static PopunjenostSobe soba(String broj, int sprat, int kapacitet, TipSobe tip, StatusSobe status, int zauzeto) {
        Spol stanari = zauzeto > 0 ? (tip == TipSobe.MUSKA ? Spol.M : Spol.Z) : null;
        return new PopunjenostSobe(new Soba((long) broj.hashCode(), broj, sprat, kapacitet, tip, status, null),
                zauzeto, stanari);
    }

    KarticaUplata kartica(long prijavaId, LocalDate zaduzen, LocalDate razduzen, int... placeniMjeseci) {
        Boravak b = new Boravak(prijavaId, "P" + prijavaId, "I", null, "19", zaduzen, razduzen);
        List<Uplata> uplate = Arrays.stream(placeniMjeseci)
                .mapToObj(m -> new Uplata(prijavaId, m, CIJENA, DANAS.minusDays(1)))
                .toList();
        return ObracunUplata.obracunaj(ag, CIJENA, List.of(b), uplate, DANAS);
    }

    @Test
    void bezAktivneGodineNemaDashboarda() {
        when(godinaDao.findAktivna()).thenReturn(Optional.empty());
        assertTrue(servis.ucitaj().isEmpty());
    }

    @Test
    void popunjenostPoSpratuBrojiSamoSobeUUpotrebi() {
        when(sobaService.getPopunjenost()).thenReturn(List.of(
                soba("1", 0, 2, TipSobe.MUSKA, StatusSobe.AKTIVNA, 2),
                soba("2", 0, 3, TipSobe.ZENSKA, StatusSobe.AKTIVNA, 1),
                soba("10", 1, 2, TipSobe.MUSKA, StatusSobe.AKTIVNA, 3),
                soba("11", 1, 4, TipSobe.ZENSKA, StatusSobe.RENOVIRANJE, 0)));

        DashboardPodaci d = servis.ucitaj().orElseThrow();

        assertEquals(List.of(new PopunjenostSprata(0, 5, 3), new PopunjenostSprata(1, 2, 2)), d.spratovi());
        assertEquals("Prizemlje", d.spratovi().getFirst().naziv());
        assertEquals("1. sprat", d.spratovi().get(1).naziv());
        // Sažetak je isti kao na ekranu Sobe: 7 mjesta, 5 zauzeto (soba 10 se ne broji preko kapaciteta).
        assertEquals(7, d.sobe().mjesta());
        assertEquals(5, d.sobe().zauzeto());
        assertEquals(2, d.sobe().slobodnoZenska());
        assertEquals(0, d.sobe().slobodnoMuska());
    }

    @Test
    void prijavePoStatusuIStraniStudenti() {
        when(studentService.getPregled(AG)).thenReturn(List.of(
                NotifikacijaPravilaStudenataTest.primljen(1, "A"),
                NotifikacijaPravilaStudenataTest.primljen(2, "B"),
                NotifikacijaPravilaStudenataTest.strani(3, "Yılmaz", StatusPrijave.PRIMLJEN, DANAS.plusDays(10)),
                NotifikacijaPravilaStudenataTest.strani(4, "Kaya", StatusPrijave.LISTA_CEKANJA, DANAS.plusYears(1)),
                NotifikacijaPravilaStudenataTest.strani(5, "Demir", StatusPrijave.ODBIJEN, DANAS.plusDays(3)),
                NotifikacijaPravilaStudenataTest.student(6, "Bez prijave", null, false, null, true, true, true)));

        DashboardPodaci d = servis.ucitaj().orElseThrow();

        assertEquals(3, d.prijavePoStatusu().get(StatusPrijave.PRIMLJEN));
        assertEquals(1, d.prijavePoStatusu().get(StatusPrijave.LISTA_CEKANJA));
        assertEquals(1, d.prijavePoStatusu().get(StatusPrijave.ODBIJEN));
        assertEquals(0, d.prijavePoStatusu().get(StatusPrijave.ISELJEN));
        assertEquals(5, d.brojPrijava());
        // Odbijeni strani se ne broji; od dva preostala, jednom boravak ističe.
        assertEquals(2, d.strani());
        assertEquals(1, d.straniBoravakIstice());
    }

    @Test
    void listaCekanjaPoSpoluIPrvihPet() {
        List<RedListeCekanja> redovi = List.of(
                NotifikacijaPravilaStudenataTest.naListi(1, Spol.Z), NotifikacijaPravilaStudenataTest.naListi(2, Spol.M),
                NotifikacijaPravilaStudenataTest.naListi(3, Spol.Z), NotifikacijaPravilaStudenataTest.naListi(4, Spol.Z),
                NotifikacijaPravilaStudenataTest.naListi(5, Spol.M), NotifikacijaPravilaStudenataTest.naListi(6, Spol.Z));
        when(listaCekanjaService.getLista(AG)).thenReturn(new ListaCekanja(redovi, List.of(), List.of()));

        DashboardPodaci d = servis.ucitaj().orElseThrow();

        assertEquals(6, d.brojNaListi());
        assertEquals(2, d.naListi(Spol.M));
        assertEquals(4, d.naListi(Spol.Z));
        assertEquals(5, d.prviNaListi(5).size());
        assertEquals(1L, d.prviNaListi(5).getFirst().prijavaId());
    }

    @Test
    void uplateDospjeliDugIDugKrozGodinu() {
        // 6.12.: počeli su X, XI i XII, a završeni X i XI.
        when(uplataService.getMatrica(AG, DANAS)).thenReturn(List.of(
                kartica(1, LocalDate.of(2026, 10, 1), null, 10, 11),                     // uredan
                kartica(2, LocalDate.of(2026, 10, 15), null, 10),                        // fali XI
                kartica(3, LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30))));     // fali XI, iselio

        DashboardPodaci d = servis.ucitaj().orElseThrow();

        assertTrue(d.cijenaUnesena());
        assertEquals(YearMonth.of(2026, 11), d.posljednjiZavrseniMjesec());
        assertEquals(new BigDecimal("330.00"), d.dospjeliDug());
        assertEquals(2, d.duzniciDospjelo());

        List<UplateMjeseca> u = d.uplate();
        assertEquals(10, u.size());
        assertEquals("X", u.getFirst().oznaka());
        assertEquals("VII", u.getLast().oznaka());
        assertEquals(new BigDecimal("330.00"), u.get(0).obaveza());
        assertEquals(new BigDecimal("330.00"), u.get(0).uplaceno());
        assertEquals(new BigDecimal("495.00"), u.get(1).obaveza());
        assertEquals(new BigDecimal("165.00"), u.get(1).uplaceno());
        assertEquals(new BigDecimal("330.00"), u.get(2).obaveza());
        assertTrue(u.get(2).poceo());
        // Januar nije počeo: obaveze još nema, iako će dvojica biti u domu.
        assertFalse(u.get(3).poceo());
        assertEquals(BigDecimal.ZERO, u.get(3).obaveza());

        // Dug kroz godinu: X 0, XI 330, XII 660 (isto kao zbir duga u matrici na danas).
        assertEquals(List.of(new BigDecimal("0.00"), new BigDecimal("330.00"), new BigDecimal("660.00")),
                d.kumulativniDug());
    }

    @Test
    void prijeKrajaPrvogMjesecaNemaDospjelogDuga() {
        Clock oktobar = Clock.fixed(LocalDate.of(2026, 10, 20).atTime(9, 0).atZone(ZONA).toInstant(), ZONA);
        servis = new DashboardService(godinaDao, sobaService, listaCekanjaService, uplataService, studentService,
                oktobar);
        when(uplataService.getMatrica(any(), any())).thenReturn(List.of());

        DashboardPodaci d = servis.ucitaj().orElseThrow();

        assertNull(d.posljednjiZavrseniMjesec());
        assertEquals(BigDecimal.ZERO, d.dospjeliDug());
    }

    @Test
    void agBezCijeneNeRusiDashboard() {
        when(uplataService.getMatrica(AG, DANAS))
                .thenThrow(new PoslovnoPraviloException("Za ovu akademsku godinu nije unesena cijena smještaja."));

        DashboardPodaci d = servis.ucitaj().orElseThrow();

        assertFalse(d.cijenaUnesena());
        assertTrue(d.uplate().isEmpty());
        assertTrue(d.kumulativniDug().isEmpty());
        assertEquals(BigDecimal.ZERO, d.dospjeliDug());
    }
}
