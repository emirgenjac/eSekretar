package ba.sczenica.esekretar.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ba.sczenica.esekretar.dao.AkademskaGodinaDao;
import ba.sczenica.esekretar.dao.UplataDao;
import ba.sczenica.esekretar.model.AkademskaGodina;
import ba.sczenica.esekretar.model.Boravak;
import ba.sczenica.esekretar.model.KarticaUplata;
import ba.sczenica.esekretar.model.Prijava;
import ba.sczenica.esekretar.model.Uplata;
import ba.sczenica.esekretar.util.TransactionManager;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

/** N-04: pravila unosa uplate (FR-12) i obavijest "neplaćen prethodni mjesec" (FR-18). */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class UplataServiceTest {

    static final long PRIJAVA = 7L;
    static final long AG_ID = 3L;
    static final BigDecimal CIJENA = new BigDecimal("165.00");
    static final LocalDate DANAS = LocalDate.of(2026, 11, 18);

    @Mock UplataDao uplataDao;
    @Mock AkademskaGodinaDao godinaDao;
    @Mock CijenaService cijenaService;
    @Mock PrijavaService prijavaService;
    @Mock TransactionManager tx;
    @Mock NotifikacijaObjava notifikacije;

    UplataService servis;
    AkademskaGodina ag;

    @BeforeEach
    void setUp() {
        TxMock.izvrsava(tx);
        ag = new AkademskaGodina("2026/2027", LocalDate.of(2026, 10, 1), LocalDate.of(2027, 7, 15));
        ag.setId(AG_ID);
        ag.setAktivna(true);
        Prijava p = new Prijava();
        p.setId(PRIJAVA);
        p.setAkademskaGodinaId(AG_ID);
        when(prijavaService.getPrijava(PRIJAVA)).thenReturn(p);
        when(prijavaService.zakljucajZaIzmjenu(PRIJAVA)).thenReturn(p);
        when(godinaDao.findById(AG_ID)).thenReturn(Optional.of(ag));
        when(godinaDao.findAktivna()).thenReturn(Optional.of(ag));
        when(cijenaService.getCijena(AG_ID)).thenReturn(CIJENA);
        when(uplataDao.findBoravciPrijave(PRIJAVA)).thenReturn(List.of(boravak(PRIJAVA, LocalDate.of(2026, 10, 5), null)));
        when(uplataDao.findByPrijava(PRIJAVA)).thenReturn(List.of());
        when(uplataDao.findByPrijavaAndMjesec(eq(PRIJAVA), any(Integer.class))).thenReturn(Optional.empty());
        when(uplataDao.insert(any())).thenReturn(99L);
        servis = new UplataService(uplataDao, godinaDao, cijenaService, prijavaService, tx, () -> 5L, notifikacije,
                Clock.fixed(DANAS.atStartOfDay(ZoneId.systemDefault()).toInstant(), ZoneId.systemDefault()));
    }

    static Boravak boravak(long prijava, LocalDate od, LocalDate doDana) {
        return new Boravak(prijava, "Prezime" + prijava, "Ime", null, "3", od, doDana);
    }

    /** TC-FR12-09 */
    @Test
    void predlozeniIznosJeCijenaAgPrijave() {
        assertEquals(CIJENA, servis.getPredlozeniIznos(PRIJAVA));
    }

    @Test
    void evidentirajUpisujeUplatuSKorisnikomIPriznanicom() {
        Long id = servis.evidentiraj(PRIJAVA, 11, new BigDecimal("165"), DANAS, " PR-2026-0412 ", "  ");

        assertEquals(99L, id);
        ArgumentCaptor<Uplata> c = ArgumentCaptor.forClass(Uplata.class);
        verify(uplataDao).insert(c.capture());
        Uplata u = c.getValue();
        assertEquals(11, u.getMjesec());
        assertEquals(new BigDecimal("165.00"), u.getIznos());
        assertEquals("PR-2026-0412", u.getBrojPriznanice());
        assertEquals(null, u.getNapomena());
        assertEquals(5L, u.getKorisnikId());
    }

    /** BUGOVI.md 11: prijava se zaključa prije čitanja boravka, pa istovremeno razduženje čeka ili je već vidljivo. */
    @Test
    void evidentirajZakljucavaPrijavuPrijeProvjereBoravka() {
        servis.evidentiraj(PRIJAVA, 11, new BigDecimal("165"), DANAS);

        InOrder redoslijed = inOrder(prijavaService, uplataDao);
        redoslijed.verify(prijavaService).zakljucajZaIzmjenu(PRIJAVA);
        redoslijed.verify(uplataDao).findBoravciPrijave(PRIJAVA);
        redoslijed.verify(uplataDao).insert(any());
    }

    /** TC-FR12-02 (servis): druga uplata za isti mjesec se odbija s porukom. */
    @Test
    void drugaUplataZaIstiMjesecSeOdbija() {
        Uplata postojeca = new Uplata(PRIJAVA, 11, CIJENA, LocalDate.of(2026, 11, 2));
        when(uplataDao.findByPrijavaAndMjesec(PRIJAVA, 11)).thenReturn(Optional.of(postojeca));

        PoslovnoPraviloException e = assertThrows(PoslovnoPraviloException.class,
                () -> servis.evidentiraj(PRIJAVA, 11, CIJENA, DANAS));
        assertTrue(e.getMessage().contains("XI već postoji uplata"), e.getMessage());
        verify(uplataDao, never()).insert(any());
    }

    /** TC-FR12-03 (servis) */
    @ParameterizedTest
    @ValueSource(ints = {8, 9, 0, 13})
    void avgustISeptembarNemajuUplatu(int mjesec) {
        assertThrows(ValidacijaException.class, () -> servis.evidentiraj(PRIJAVA, mjesec, CIJENA, DANAS));
        verify(uplataDao, never()).insert(any());
    }

    @Test
    void mjesecPrijeZaduzenjaSeOdbija() {
        when(uplataDao.findBoravciPrijave(PRIJAVA)).thenReturn(List.of(boravak(PRIJAVA, LocalDate.of(2026, 11, 4), null)));

        PoslovnoPraviloException e = assertThrows(PoslovnoPraviloException.class,
                () -> servis.evidentiraj(PRIJAVA, 10, CIJENA, DANAS));
        assertTrue(e.getMessage().contains("nije bio u domu u mjesecu X"), e.getMessage());
    }

    @Test
    void uplataUnaprijedZaAktivnogStudentaJeDozvoljena() {
        servis.evidentiraj(PRIJAVA, 1, CIJENA, DANAS);
        verify(uplataDao).insert(any());
    }

    @Test
    void mjesecPoslijeRazduzenjaSeOdbija() {
        when(uplataDao.findBoravciPrijave(PRIJAVA))
                .thenReturn(List.of(boravak(PRIJAVA, LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 20))));
        assertThrows(PoslovnoPraviloException.class, () -> servis.evidentiraj(PRIJAVA, 11, CIJENA, DANAS));
    }

    @Test
    void studentBezSmjestajaNemaUplata() {
        when(uplataDao.findBoravciPrijave(PRIJAVA)).thenReturn(List.of());
        assertThrows(PoslovnoPraviloException.class, () -> servis.evidentiraj(PRIJAVA, 11, CIJENA, DANAS));
    }

    @Test
    void neispravanIznosIDatumSeOdbijaju() {
        ValidacijaException e = assertThrows(ValidacijaException.class,
                () -> servis.evidentiraj(PRIJAVA, 11, BigDecimal.ZERO, DANAS.plusDays(1)));
        assertTrue(e.getGreske().containsKey("iznos"));
        assertTrue(e.getGreske().containsKey("datum"));
        assertThrows(ValidacijaException.class, () -> servis.evidentiraj(PRIJAVA, 11, null, DANAS));
        assertThrows(ValidacijaException.class, () -> servis.evidentiraj(PRIJAVA, 11, new BigDecimal("10000"), DANAS));
        assertThrows(ValidacijaException.class, () -> servis.evidentiraj(PRIJAVA, 11, new BigDecimal("1.005"), DANAS));
        assertThrows(ValidacijaException.class, () -> servis.evidentiraj(PRIJAVA, 11, CIJENA, null));
        assertThrows(ValidacijaException.class,
                () -> servis.evidentiraj(PRIJAVA, 11, CIJENA, DANAS, "x".repeat(51), null));
        verify(uplataDao, never()).insert(any());
    }

    /** BUGOVI 6: bez rata, uplata za mjesec je tačno cijena AG; drugi iznos se odbija s porukom koja kaže cijenu. */
    @ParameterizedTest
    @ValueSource(strings = {"1", "164.99", "165.01", "330", "9999.99"})
    void uplataRazlicitaOdCijeneSeOdbija(String iznos) {
        ValidacijaException e = assertThrows(ValidacijaException.class,
                () -> servis.evidentiraj(PRIJAVA, 11, new BigDecimal(iznos), DANAS));
        assertEquals("Uplata za XI mora biti tačno 165,00 KM (cijena smještaja za ovu akademsku godinu). "
                + "Djelimične uplate i preplate se ne unose.", e.getGreske().get("iznos"));
        verify(uplataDao, never()).insert(any());
    }

    @Test
    void izmjenaNeMijenjaMjesec() {
        Uplata postojeca = new Uplata(PRIJAVA, 11, CIJENA, DANAS);
        postojeca.setId(1L);
        when(uplataDao.findById(1L)).thenReturn(Optional.of(postojeca));
        Uplata izmjena = new Uplata(PRIJAVA, 12, CIJENA, DANAS);
        izmjena.setId(1L);

        assertThrows(ValidacijaException.class, () -> servis.izmijeni(izmjena));

        izmjena.setMjesec(11);
        izmjena.setDatumUplate(DANAS.minusDays(3));
        izmjena.setBrojPriznanice("PR-7");
        servis.izmijeni(izmjena);
        verify(uplataDao).update(izmjena);
        assertEquals(CIJENA, izmjena.getIznos());
    }

    /** BUGOVI 6: ni izmjena ne može ostaviti iznos različit od cijene AG. */
    @Test
    void izmjenaIznosaRazlicitogOdCijeneSeOdbija() {
        Uplata postojeca = new Uplata(PRIJAVA, 11, CIJENA, DANAS);
        postojeca.setId(1L);
        when(uplataDao.findById(1L)).thenReturn(Optional.of(postojeca));
        Uplata izmjena = new Uplata(PRIJAVA, 11, new BigDecimal("150"), DANAS);
        izmjena.setId(1L);

        ValidacijaException e = assertThrows(ValidacijaException.class, () -> servis.izmijeni(izmjena));
        assertTrue(e.getMessage().contains("mora biti tačno 165,00 KM"), e.getMessage());
        verify(uplataDao, never()).update(any());
    }

    @Test
    void matricaSlaziBoravkeIUplatePoPrijavi() {
        when(uplataDao.findBoravci(AG_ID)).thenReturn(List.of(
                boravak(1L, LocalDate.of(2026, 10, 1), null),
                boravak(2L, LocalDate.of(2026, 10, 1), LocalDate.of(2026, 11, 3)),
                boravak(2L, LocalDate.of(2026, 11, 3), null)));
        when(uplataDao.findByGodina(AG_ID)).thenReturn(List.of(
                new Uplata(1L, 10, CIJENA, DANAS), new Uplata(1L, 11, CIJENA, DANAS), new Uplata(2L, 10, CIJENA, DANAS)));

        List<KarticaUplata> m = servis.getMatrica(AG_ID);

        assertEquals(2, m.size());
        assertEquals(new BigDecimal("0.00"), m.get(0).dug());
        assertEquals(CIJENA, m.get(1).dug());
        assertEquals(List.of(m.get(1)), servis.getDugovanja(AG_ID));
    }

    /** TC-FR18-01 (servis): ko je bio u domu u X i nije platio X, ide u obavijest; kad plati, obavijest nestaje. */
    /** Bug 10: razduženi s uplatom poslije razduženja je u listi za povrat, a ne u dužnicima. */
    @Test
    void preplataPoslijeRazduzenjaJeZaPovrat() {
        when(uplataDao.findBoravci(AG_ID)).thenReturn(List.of(
                boravak(1L, LocalDate.of(2026, 10, 1), null),
                boravak(2L, LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 31))));
        when(uplataDao.findByGodina(AG_ID)).thenReturn(List.of(
                new Uplata(2L, 10, CIJENA, DANAS), new Uplata(2L, 6, CIJENA, DANAS)));

        List<KarticaUplata> povrat = servis.getZaPovrat(AG_ID, DANAS);

        assertEquals(1, povrat.size());
        assertEquals(2L, povrat.get(0).prijavaId());
        assertEquals(CIJENA, povrat.get(0).zaPovrat());
        assertTrue(servis.getDugovanja(AG_ID).stream().noneMatch(k -> k.prijavaId() == 2L));
    }

    /** Bug 10: dijalog razduženja dobije uplate za mjesece poslije datuma. */
    @Test
    void uplatePoslijeRazduzenjaZaDijalog() {
        when(uplataDao.findByPrijava(PRIJAVA)).thenReturn(List.of(
                new Uplata(PRIJAVA, 10, CIJENA, DANAS), new Uplata(PRIJAVA, 6, CIJENA, DANAS)));

        assertEquals(List.of(6), servis.getUplatePoslijeRazduzenja(PRIJAVA, LocalDate.of(2026, 10, 31)).stream()
                .map(m -> m.broj()).toList());
        assertTrue(servis.getUplatePoslijeRazduzenja(PRIJAVA, LocalDate.of(2027, 6, 30)).isEmpty());

        when(uplataDao.findBoravciPrijave(PRIJAVA)).thenReturn(List.of());
        assertTrue(servis.getUplatePoslijeRazduzenja(PRIJAVA, LocalDate.of(2026, 10, 31)).isEmpty());
    }

    @Test
    void obavijestONeplacenomPrethodnomMjesecu() {
        when(uplataDao.findBoravci(AG_ID)).thenReturn(List.of(
                boravak(1L, LocalDate.of(2026, 10, 1), null),
                boravak(2L, LocalDate.of(2026, 11, 4), null)));
        when(uplataDao.findByGodina(AG_ID)).thenReturn(List.of());

        assertEquals(1, servis.provjeriNeplacenPrethodniMjesec());
        ArgumentCaptor<String> poruka = ArgumentCaptor.forClass(String.class);
        verify(notifikacije).objavi(eq(UplataService.KLJUC_NEPLACEN), anyString(), poruka.capture());
        assertTrue(poruka.getValue().startsWith("X 2026 nije platilo 1 student: Prezime1 Ime"), poruka.getValue());

        when(uplataDao.findByGodina(AG_ID)).thenReturn(List.of(new Uplata(1L, 10, CIJENA, DANAS)));
        assertEquals(0, servis.provjeriNeplacenPrethodniMjesec());
        verify(notifikacije).ukloni(UplataService.KLJUC_NEPLACEN);
    }

    /** BUGOVI.md 25: poslije uplate koja ne mijenja spisak dužnika obavijest se ne objavljuje ponovo. */
    @Test
    void istiSpisakDuznikaSeNeObjavljujePonovo() {
        when(uplataDao.findBoravci(AG_ID)).thenReturn(List.of(
                boravak(1L, LocalDate.of(2026, 10, 1), null),
                boravak(2L, LocalDate.of(2026, 11, 4), null)));
        when(uplataDao.findByGodina(AG_ID)).thenReturn(List.of());

        servis.provjeriNeplacenPrethodniMjesec();
        servis.provjeriNeplacenPrethodniMjesec();
        verify(notifikacije, times(1)).objavi(eq(UplataService.KLJUC_NEPLACEN), anyString(), anyString());

        when(uplataDao.findBoravci(AG_ID)).thenReturn(List.of(
                boravak(1L, LocalDate.of(2026, 10, 1), null),
                boravak(2L, LocalDate.of(2026, 10, 1), null)));
        servis.provjeriNeplacenPrethodniMjesec();
        verify(notifikacije, times(2)).objavi(eq(UplataService.KLJUC_NEPLACEN), anyString(), anyString());
    }

    /** Poslije vraćanja backupa isti spisak se opet objavi, jer ga u vraćenoj bazi možda nema. */
    @Test
    void poslijeVracanjaBazeSeObavijestOpetObjavi() {
        when(uplataDao.findBoravci(AG_ID)).thenReturn(List.of(boravak(1L, LocalDate.of(2026, 10, 1), null)));
        when(uplataDao.findByGodina(AG_ID)).thenReturn(List.of());

        servis.provjeriNeplacenPrethodniMjesec();
        servis.zaboraviObjavljeno();
        servis.provjeriNeplacenPrethodniMjesec();

        verify(notifikacije, times(2)).objavi(eq(UplataService.KLJUC_NEPLACEN), anyString(), anyString());
    }

    @Test
    void uSeptembruNemaObavijesti() {
        UplataService oktobar = new UplataService(uplataDao, godinaDao, cijenaService, prijavaService, tx, () -> 5L,
                notifikacije, Clock.fixed(LocalDate.of(2026, 10, 10).atStartOfDay(ZoneId.systemDefault()).toInstant(),
                ZoneId.systemDefault()));
        assertEquals(0, oktobar.provjeriNeplacenPrethodniMjesec());
        verify(notifikacije).ukloni(UplataService.KLJUC_NEPLACEN);
        verify(notifikacije, never()).objavi(anyString(), anyString(), anyString());
    }

    @Test
    void greskaObavijestiNeKvariSnimanje() {
        when(uplataDao.findBoravci(AG_ID)).thenThrow(new IllegalStateException("baza"));
        assertEquals(99L, servis.evidentiraj(PRIJAVA, 11, CIJENA, DANAS));
    }
}
