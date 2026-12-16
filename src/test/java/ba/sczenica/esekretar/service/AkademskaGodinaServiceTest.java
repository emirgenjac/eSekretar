package ba.sczenica.esekretar.service;

import static ba.sczenica.esekretar.service.CijenaServiceTest.cijena;
import static ba.sczenica.esekretar.service.CijenaServiceTest.godina;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ba.sczenica.esekretar.dao.AkademskaGodinaDao;
import ba.sczenica.esekretar.dao.CijenaSmjestajaDao;
import ba.sczenica.esekretar.model.AkademskaGodina;
import ba.sczenica.esekretar.model.AkademskaGodinaPregled;
import ba.sczenica.esekretar.model.StatusAkademskeGodine;
import ba.sczenica.esekretar.util.TransactionManager;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class AkademskaGodinaServiceTest {

    private static final Clock DANAS = Clock.fixed(
            LocalDate.of(2026, 11, 29).atStartOfDay(ZoneId.systemDefault()).toInstant(), ZoneId.systemDefault());

    @Mock
    private AkademskaGodinaDao godinaDao;
    @Mock
    private CijenaSmjestajaDao cijenaDao;
    @Mock
    private CijenaService cijenaService;
    @Mock
    private TransactionManager tx;

    private AkademskaGodinaService servis;
    private AkademskaGodina ag2526;
    private AkademskaGodina ag2627;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        servis = new AkademskaGodinaService(godinaDao, cijenaDao, cijenaService, tx, DANAS);
        ag2526 = godina(1L, 2025, false);
        ag2627 = godina(2L, 2026, true);
        lenient().when(tx.inTransaction(any(Supplier.class)))
                .thenAnswer(inv -> ((Supplier<?>) inv.getArgument(0)).get());
        lenient().doAnswer(inv -> {
            ((Runnable) inv.getArgument(0)).run();
            return null;
        }).when(tx).inTransaction(any(Runnable.class));
    }

    @Test
    void kreirajRacunaNazivIUpisujeNeaktivnu() {
        when(godinaDao.findAll()).thenReturn(List.of(ag2526, ag2627));
        when(godinaDao.findByNaziv("2027/2028")).thenReturn(Optional.empty());
        when(godinaDao.insert(any())).thenReturn(3L);
        AkademskaGodina nova = new AkademskaGodina(null, LocalDate.of(2027, 10, 1), LocalDate.of(2028, 7, 15));
        nova.setAktivna(true);

        assertEquals(3L, servis.kreiraj(nova));
        assertEquals("2027/2028", nova.getNaziv());
        assertFalse(nova.isAktivna());
    }

    /** TC-FR04-04 */
    @Test
    void krajMoraBitiPoslijePocetka() {
        AkademskaGodina g = new AkademskaGodina(null, LocalDate.of(2028, 7, 15), LocalDate.of(2027, 10, 1));

        ValidacijaException e = assertThrows(ValidacijaException.class, () -> servis.kreiraj(g));

        assertTrue(e.getGreske().containsKey("datumDo"));
        verify(godinaDao, never()).insert(any());
    }

    @Test
    void datumiSuObavezniIPeriodNajvisejGodinu() {
        ValidacijaException e = assertThrows(ValidacijaException.class,
                () -> servis.kreiraj(new AkademskaGodina()));
        assertEquals(2, e.getGreske().size());

        assertThrows(ValidacijaException.class, () -> servis.kreiraj(
                new AkademskaGodina(null, LocalDate.of(2027, 10, 1), LocalDate.of(2028, 10, 2))));
    }

    @Test
    void duplaAgSeOdbija() {
        when(godinaDao.findByNaziv("2026/2027")).thenReturn(Optional.of(ag2627));

        assertThrows(PoslovnoPraviloException.class, () -> servis.kreiraj(
                new AkademskaGodina(null, LocalDate.of(2026, 9, 1), LocalDate.of(2027, 7, 15))));
        verify(godinaDao, never()).insert(any());
    }

    @Test
    void preklapanjePeriodaSeOdbija() {
        // Stara AG unesena prije pravila o kraju do 31.07. traje do kraja augusta.
        AkademskaGodina stara = new AkademskaGodina("2026/2027", LocalDate.of(2026, 10, 1), LocalDate.of(2027, 8, 31));
        when(godinaDao.findByNaziv("2027/2028")).thenReturn(Optional.empty());
        when(godinaDao.findAll()).thenReturn(List.of(stara));

        PoslovnoPraviloException e = assertThrows(PoslovnoPraviloException.class, () -> servis.kreiraj(
                new AkademskaGodina(null, LocalDate.of(2027, 8, 15), LocalDate.of(2028, 7, 15))));
        assertTrue(e.getMessage().contains("2026/2027"));
    }

    /** BUGOVI 8: AG počinje u avgustu, septembru ili oktobru. */
    @Test
    void pocetakSamoOdAvgustaDoOktobra() {
        assertEquals(Map.of("datumOd", "Akademska godina počinje u avgustu, septembru ili oktobru."),
                greske(LocalDate.of(2031, 1, 10), LocalDate.of(2031, 7, 15)));
        assertTrue(greske(LocalDate.of(2027, 7, 31), LocalDate.of(2028, 7, 15)).containsKey("datumOd"));
        assertTrue(greske(LocalDate.of(2027, 11, 1), LocalDate.of(2028, 7, 15)).containsKey("datumOd"));
        assertTrue(greske(LocalDate.of(2028, 2, 29), LocalDate.of(2029, 2, 28)).containsKey("datumOd"));
        verify(godinaDao, never()).insert(any());
    }

    /** BUGOVI 8: AG završava sljedeće godine, najkasnije 31.07. */
    @Test
    void krajNajkasnije31JulaSljedeceGodine() {
        assertEquals(Map.of("datumDo", "Akademska godina završava 2028. godine, najkasnije 31.07.2028."),
                greske(LocalDate.of(2027, 10, 1), LocalDate.of(2028, 8, 1)));
        assertTrue(greske(LocalDate.of(2027, 10, 1), LocalDate.of(2027, 10, 2)).containsKey("datumDo"));
        assertTrue(greske(LocalDate.of(2027, 8, 1), LocalDate.of(2027, 12, 31)).containsKey("datumDo"));
        verify(godinaDao, never()).insert(any());
    }

    /** BUGOVI 8: godina početka od 2000. do pet godina unaprijed (danas je 2026). */
    @Test
    void godinaURazumnomRasponu() {
        assertEquals(Map.of("datumOd", "Godina početka mora biti između 2000 i 2031."),
                greske(LocalDate.of(1900, 10, 1), LocalDate.of(1901, 7, 15)));
        assertTrue(greske(LocalDate.of(9998, 10, 1), LocalDate.of(9999, 7, 15)).containsKey("datumOd"));
        assertTrue(greske(LocalDate.of(2032, 10, 1), LocalDate.of(2033, 7, 15)).containsKey("datumOd"));
        verify(godinaDao, never()).insert(any());
    }

    @Test
    void graniceSuDozvoljene() {
        when(godinaDao.findByNaziv(any())).thenReturn(Optional.empty());
        when(godinaDao.findAll()).thenReturn(List.of());
        when(godinaDao.insert(any())).thenReturn(3L);

        assertEquals(3L, servis.kreiraj(new AkademskaGodina(null, LocalDate.of(2000, 8, 1), LocalDate.of(2001, 7, 31))));
        assertEquals(3L, servis.kreiraj(new AkademskaGodina(null, LocalDate.of(2031, 10, 31), LocalDate.of(2032, 1, 1))));
    }

    @Test
    void nazivIdeOdGodineKadAgPocinje() {
        assertEquals("2027/2028", AkademskaGodina.nazivZa(LocalDate.of(2027, 8, 1)));
        assertEquals("2027/2028", AkademskaGodina.nazivZa(LocalDate.of(2027, 12, 31)));
        assertEquals("2030/2031", AkademskaGodina.nazivZa(LocalDate.of(2031, 1, 10)));
        assertEquals("2030/2031", AkademskaGodina.nazivZa(LocalDate.of(2031, 7, 31)));
    }

    private Map<String, String> greske(LocalDate od, LocalDate kraj) {
        return assertThrows(ValidacijaException.class,
                () -> servis.kreiraj(new AkademskaGodina(null, od, kraj))).getGreske();
    }

    @Test
    void kreirajSaCijenomRadiUTransakciji() {
        when(cijenaService.validiraj(any(), any(), any())).thenReturn(new java.util.LinkedHashMap<>());
        when(godinaDao.findAll()).thenReturn(List.of(ag2627));
        when(godinaDao.findByNaziv("2027/2028")).thenReturn(Optional.empty());
        when(godinaDao.insert(any())).thenReturn(3L);
        BigDecimal iznos = new BigDecimal("165.00");

        servis.kreirajSaCijenom(servis.predloziNovu(), iznos, null, "UO 1/27");

        verify(tx).inTransaction(any(Supplier.class));
        verify(cijenaService).postaviCijenu(3L, iznos, null, "UO 1/27");
    }

    @Test
    void kreirajSaCijenomSkupljaSveGreske() {
        when(cijenaService.validiraj(any(), any(), any()))
                .thenReturn(new java.util.LinkedHashMap<>(Map.of("iznos", "Unesite cijenu.")));

        ValidacijaException e = assertThrows(ValidacijaException.class,
                () -> servis.kreirajSaCijenom(new AkademskaGodina(), null, null, null));

        assertEquals(3, e.getGreske().size());
        verify(godinaDao, never()).insert(any());
    }

    @Test
    void predlogJeGodinaNakonZadnje() {
        when(godinaDao.findAll()).thenReturn(List.of(ag2526, ag2627));

        AkademskaGodina p = servis.predloziNovu();

        assertEquals("2027/2028", p.getNaziv());
        assertEquals(LocalDate.of(2027, 10, 1), p.getDatumOd());
        assertEquals(LocalDate.of(2028, 7, 15), p.getDatumDo());
    }

    /** TC-FR04-01 (servisni dio): deaktivacija stare i aktivacija nove u jednoj transakciji. */
    @Test
    void postaviAktivnuUTransakciji() {
        when(godinaDao.findById(3L)).thenReturn(Optional.of(godina(3L, 2027, false)));
        when(cijenaDao.findByGodina(3L)).thenReturn(Optional.of(cijena(3L, "165.00")));

        servis.postaviAktivnu(3L);

        verify(tx).inTransaction(any(Runnable.class));
        verify(godinaDao).postaviAktivnu(3L);
    }

    @Test
    void agBezCijeneSeNeMozeAktivirati() {
        when(godinaDao.findById(3L)).thenReturn(Optional.of(godina(3L, 2027, false)));
        when(cijenaDao.findByGodina(3L)).thenReturn(Optional.empty());

        assertThrows(PoslovnoPraviloException.class, () -> servis.postaviAktivnu(3L));
        verify(godinaDao, never()).postaviAktivnu(any());
    }

    @Test
    void vecAktivnaSeNeDira() {
        when(godinaDao.findById(2L)).thenReturn(Optional.of(ag2627));

        servis.postaviAktivnu(2L);

        verify(godinaDao, never()).postaviAktivnu(any());
    }

    @Test
    void obrisiSamoNeaktivnuBezPrijava() {
        when(godinaDao.findById(2L)).thenReturn(Optional.of(ag2627));
        assertThrows(PoslovnoPraviloException.class, () -> servis.obrisi(2L));

        when(godinaDao.findById(1L)).thenReturn(Optional.of(ag2526));
        when(godinaDao.countPrijavePoGodini()).thenReturn(Map.of(1L, 71));
        assertThrows(PoslovnoPraviloException.class, () -> servis.obrisi(1L));
        verify(godinaDao, never()).delete(any());

        AkademskaGodina prazna = godina(3L, 2027, false);
        when(godinaDao.findById(3L)).thenReturn(Optional.of(prazna));
        servis.obrisi(3L);
        verify(cijenaDao).deleteByGodina(3L);
        verify(godinaDao).delete(3L);
    }

    @Test
    void mjeseciObracunaUkljucujuMaj() {
        assertEquals(List.of(10, 11, 12, 1, 2, 3, 4, 5, 6, 7), AkademskaGodinaService.mjeseciObracuna(ag2627));

        when(godinaDao.findAktivna()).thenReturn(Optional.of(ag2627));
        assertEquals(10, servis.getMjeseciObracuna().size());
    }

    @Test
    void bezAktivneAgGreska() {
        when(godinaDao.findAktivna()).thenReturn(Optional.empty());
        assertThrows(PoslovnoPraviloException.class, () -> servis.getAktivna());
    }

    @Test
    void pregledRacunaStatusCijenuIPrijave() {
        AkademskaGodina ag2728 = godina(3L, 2027, false);
        when(godinaDao.findAll()).thenReturn(List.of(ag2526, ag2627, ag2728));
        when(cijenaDao.findHistorija()).thenReturn(List.of(cijena(2L, "165.00"), cijena(1L, "150.00")));
        when(godinaDao.countPrijavePoGodini()).thenReturn(Map.of(1L, 74, 2L, 69));

        List<AkademskaGodinaPregled> p = servis.getPregled();

        assertEquals(StatusAkademskeGodine.ZATVORENA, p.get(0).status());
        assertEquals(StatusAkademskeGodine.AKTIVNA, p.get(1).status());
        assertEquals(StatusAkademskeGodine.U_PRIPREMI, p.get(2).status());
        assertEquals(new BigDecimal("150.00"), p.get(0).iznos());
        assertNull(p.get(2).iznos());
        assertEquals(74, p.get(0).brojPrijava());
        assertEquals(0, p.get(2).brojPrijava());
        assertFalse(p.get(0).cijenaIzmjenjiva());
        assertFalse(p.get(1).cijenaIzmjenjiva());
        assertTrue(p.get(2).cijenaIzmjenjiva());
    }

    @Test
    void statusBezAktivneAgPoDatumu() {
        LocalDate danas = LocalDate.of(2026, 11, 29);
        assertEquals(StatusAkademskeGodine.ZATVORENA, StatusAkademskeGodine.odredi(ag2526, null, danas));
        assertEquals(StatusAkademskeGodine.U_PRIPREMI,
                StatusAkademskeGodine.odredi(godina(3L, 2027, false), null, danas));
    }

    /** BUGOVI.md 9: zaključavanje AG ide prije provjere naziva i preklapanja, sve u jednoj transakciji. */
    @Test
    @SuppressWarnings("unchecked")
    void kreirajZakljucavaPrijeProvjere() {
        when(godinaDao.findAll()).thenReturn(List.of(ag2627));
        when(godinaDao.findByNaziv("2027/2028")).thenReturn(Optional.empty());
        when(godinaDao.insert(any())).thenReturn(3L);

        servis.kreiraj(new AkademskaGodina(null, LocalDate.of(2027, 10, 1), LocalDate.of(2028, 7, 15)));

        verify(tx).inTransaction(any(Supplier.class));
        InOrder redoslijed = inOrder(godinaDao);
        redoslijed.verify(godinaDao).zakljucajSve();
        redoslijed.verify(godinaDao).findByNaziv("2027/2028");
        redoslijed.verify(godinaDao).findAll();
        redoslijed.verify(godinaDao).insert(any());
    }
}
