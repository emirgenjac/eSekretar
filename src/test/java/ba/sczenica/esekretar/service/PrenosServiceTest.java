package ba.sczenica.esekretar.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ba.sczenica.esekretar.dao.AkademskaGodinaDao;
import ba.sczenica.esekretar.dao.PrenosDao;
import ba.sczenica.esekretar.model.AkademskaGodina;
import ba.sczenica.esekretar.model.KandidatZaPrenos;
import ba.sczenica.esekretar.model.KarticaUplata;
import ba.sczenica.esekretar.model.Prijava;
import ba.sczenica.esekretar.model.RezultatPrenosa;
import ba.sczenica.esekretar.model.StatusPrijave;
import ba.sczenica.esekretar.util.TransactionManager;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

/** M-04: prenos u novu AG (FR-13). */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class PrenosServiceTest {

    static final long IZ = 1L;
    static final long U = 2L;

    @Mock PrenosDao prenosDao;
    @Mock AkademskaGodinaDao godinaDao;
    @Mock PrijavaService prijavaService;
    @Mock UplataService uplataService;
    @Mock TransactionManager tx;

    PrenosService servis;

    @BeforeEach
    void setUp() {
        TxMock.izvrsava(tx);
        AkademskaGodina ag2026 = godina(IZ, 2026, true);
        AkademskaGodina ag2027 = godina(U, 2027, false);
        when(godinaDao.findById(IZ)).thenReturn(Optional.of(ag2026));
        when(godinaDao.findById(U)).thenReturn(Optional.of(ag2027));
        when(godinaDao.findAll()).thenReturn(List.of(godina(5L, 2025, false), ag2026, ag2027));
        servis = new PrenosService(prenosDao, godinaDao, prijavaService, uplataService, tx);
    }

    static AkademskaGodina godina(long id, int pocetak, boolean aktivna) {
        LocalDate od = LocalDate.of(pocetak, 10, 1);
        AkademskaGodina g = new AkademskaGodina(AkademskaGodina.nazivZa(od), od, LocalDate.of(pocetak + 1, 7, 15));
        g.setId(id);
        g.setAktivna(aktivna);
        return g;
    }

    static KandidatZaPrenos kandidat(long prijavaId, StatusPrijave status, String godina, Integer trajanje,
                                     String soba, boolean uCilju) {
        return new KandidatZaPrenos(prijavaId, prijavaId * 10, "Amar", "Hodžić", "Senad", status,
                "Politehnički fakultet", godina, trajanje, 2025, "2651", soba, uCilju, null);
    }

    @Test
    void godinaStudijaIZavrsnaGodina() {
        assertEquals("III", kandidat(1, StatusPrijave.PRIMLJEN, "II", 4, null, false).sljedecaGodinaStudija());
        KandidatZaPrenos zavrsna = kandidat(1, StatusPrijave.PRIMLJEN, "IV", 4, null, false);
        assertTrue(zavrsna.zavrsnaGodina());
        assertEquals("IV", zavrsna.sljedecaGodinaStudija());
        KandidatZaPrenos apsolvent = kandidat(1, StatusPrijave.PRIMLJEN, "apsolvent", 4, null, false);
        assertFalse(apsolvent.zavrsnaGodina());
        assertEquals("apsolvent", apsolvent.sljedecaGodinaStudija());
        assertEquals("II", kandidat(1, StatusPrijave.PRIMLJEN, "I", null, null, false).sljedecaGodinaStudija());
    }

    @Test
    void ciljneSuSamoKasnijeGodine() {
        assertEquals(List.of(U), servis.getCiljneGodine(IZ).stream().map(AkademskaGodina::getId).toList());
        assertEquals(List.of(U, IZ, 5L), servis.getGodine().stream().map(AkademskaGodina::getId).toList());
    }

    @Test
    void kandidatiDobijajuDugIzIzvorneGodine() {
        when(prenosDao.findKandidati(IZ, U)).thenReturn(List.of(
                kandidat(7, StatusPrijave.PRIMLJEN, "II", 4, "20", false),
                kandidat(8, StatusPrijave.ISELJEN, "I", 4, null, false)));
        when(uplataService.getMatrica(IZ)).thenReturn(List.of(kartica(7L, "330.00")));

        List<KandidatZaPrenos> l = servis.getKandidati(IZ, U);

        assertEquals(0, new BigDecimal("330.00").compareTo(l.get(0).dug()));
        assertTrue(l.get(0).imaDug());
        assertNull(l.get(1).dug());
    }

    @Test
    void bezCijeneKandidatiIduBezDuga() {
        when(prenosDao.findKandidati(IZ, U)).thenReturn(List.of(kandidat(7, StatusPrijave.PRIMLJEN, "II", 4, null,
                false)));
        when(uplataService.getMatrica(IZ)).thenThrow(new PoslovnoPraviloException("Nema cijene."));

        assertNull(servis.getKandidati(IZ, U).getFirst().dug());
    }

    @Test
    void prenosPraviNovuPrijavuBezUgovoraUvjerenjaISobe() {
        when(prenosDao.findKandidati(IZ, U)).thenReturn(List.of(kandidat(7, StatusPrijave.PRIMLJEN, "II", 4, "20",
                false)));
        when(prijavaService.kreirajPrenosom(any(), anyString())).thenReturn(100L);

        RezultatPrenosa r = servis.prenesi(IZ, U, List.of(7L), PrenosService.Opcije.PODRAZUMIJEVANO);

        assertEquals(List.of(100L), r.novePrijave());
        ArgumentCaptor<Prijava> nova = ArgumentCaptor.forClass(Prijava.class);
        verify(prijavaService).kreirajPrenosom(nova.capture(), eq("Prenos iz 2026/2027"));
        Prijava p = nova.getValue();
        assertEquals(70L, p.getStudentId());
        assertEquals(U, p.getAkademskaGodinaId());
        assertEquals(7L, p.getPrethodnaPrijavaId());
        assertEquals("III", p.getGodinaStudijaCiklus());
        assertEquals(4, p.getTrajanjeStudija());
        assertEquals(2025, p.getGodinaUpisa());
        assertEquals("2651", p.getBrojKartice());
        assertEquals("Politehnički fakultet", p.getFakultet());
        assertEquals("Preneseno iz 2026/2027, soba 20.", p.getNapomena());
        assertNull(p.getBrojUgovora());
        assertNull(p.getBodovi());
        assertFalse(p.isLjekarskoUvjerenje());
        assertFalse(p.isFakultetskoUvjerenje());
    }

    @Test
    void opcijeIskljuceneZadrzavajuGodinuIBezSobe() {
        when(prenosDao.findKandidati(IZ, U)).thenReturn(List.of(kandidat(7, StatusPrijave.PRIMLJEN, "II", 4, "20",
                false)));

        servis.prenesi(IZ, U, List.of(7L), new PrenosService.Opcije(false, false));

        ArgumentCaptor<Prijava> nova = ArgumentCaptor.forClass(Prijava.class);
        verify(prijavaService).kreirajPrenosom(nova.capture(), anyString());
        assertEquals("II", nova.getValue().getGodinaStudijaCiklus());
        assertEquals("Preneseno iz 2026/2027.", nova.getValue().getNapomena());
    }

    @Test
    void koVecImaPrijavuUCiljuSePreskace() {
        when(prenosDao.findKandidati(IZ, U)).thenReturn(List.of(
                kandidat(7, StatusPrijave.PRIMLJEN, "II", 4, null, true),
                kandidat(8, StatusPrijave.PRIMLJEN, "I", 4, null, false)));
        when(prijavaService.kreirajPrenosom(any(), anyString())).thenReturn(101L);

        RezultatPrenosa r = servis.prenesi(IZ, U, List.of(7L, 8L, 8L), PrenosService.Opcije.PODRAZUMIJEVANO);

        assertEquals(1, r.preneseno());
        assertEquals(1, r.preskoceno());
    }

    @Test
    void prijavaIzDrugeGodineRusiCijeliPrenos() {
        when(prenosDao.findKandidati(IZ, U)).thenReturn(List.of(kandidat(7, StatusPrijave.PRIMLJEN, "II", 4, null,
                false)));

        assertThrows(PoslovnoPraviloException.class,
                () -> servis.prenesi(IZ, U, List.of(7L, 999L), PrenosService.Opcije.PODRAZUMIJEVANO));
    }

    @Test
    void prenosSamoUKasnijuGodinuISNecimOdabranim() {
        assertThrows(PoslovnoPraviloException.class,
                () -> servis.prenesi(U, IZ, List.of(7L), PrenosService.Opcije.PODRAZUMIJEVANO));
        assertThrows(PoslovnoPraviloException.class,
                () -> servis.prenesi(IZ, U, List.of(), PrenosService.Opcije.PODRAZUMIJEVANO));
        verify(prijavaService, never()).kreirajPrenosom(any(), anyString());
    }

    static KarticaUplata kartica(Long prijavaId, String dug) {
        BigDecimal d = new BigDecimal(dug);
        return new KarticaUplata(prijavaId, "", "20", true, null, null, BigDecimal.ZERO, List.of(), d,
                BigDecimal.ZERO, d, d, LocalDate.of(2027, 7, 15));
    }
}
