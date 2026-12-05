package ba.sczenica.esekretar.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ba.sczenica.esekretar.dao.ListaCekanjaDao;
import ba.sczenica.esekretar.model.ListaCekanja;
import ba.sczenica.esekretar.model.PopunjenostSobe;
import ba.sczenica.esekretar.model.Prijava;
import ba.sczenica.esekretar.model.RedListeCekanja;
import ba.sczenica.esekretar.model.Soba;
import ba.sczenica.esekretar.model.SobaFilter;
import ba.sczenica.esekretar.model.Spol;
import ba.sczenica.esekretar.model.StatusPrijave;
import ba.sczenica.esekretar.model.StatusSobe;
import ba.sczenica.esekretar.model.TipSobe;
import ba.sczenica.esekretar.util.TransactionManager;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

/** M-03: rang liste čekanja, primi (prijem + zaduženje), odbij i izmjena bodova (FR-10). */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ListaCekanjaServiceTest {

    static final long AG = 3L;
    static final LocalDate DATUM = LocalDate.of(2026, 11, 18);

    @Mock ListaCekanjaDao listaDao;
    @Mock PrijavaService prijavaService;
    @Mock SmjestajService smjestajService;
    @Mock SobaService sobaService;
    @Mock TransactionManager tx;

    ListaCekanjaService servis;

    @BeforeEach
    void setUp() {
        TxMock.izvrsava(tx);
        servis = new ListaCekanjaService(listaDao, prijavaService, smjestajService, sobaService, tx);
    }

    static RedListeCekanja red(long prijavaId, String prezime, Spol spol, StatusPrijave status, String bodovi,
                               LocalDate datumPrijave, boolean naknadno) {
        return new RedListeCekanja(prijavaId, prijavaId * 10, "Ime", prezime, null, spol, status, "Pravni fakultet",
                "I", bodovi == null ? null : new BigDecimal(bodovi), datumPrijave, null, naknadno, null, null, null, 0);
    }

    static RedListeCekanja naListi(long id, String bodovi, LocalDate datum) {
        return red(id, "P" + id, Spol.Z, StatusPrijave.LISTA_CEKANJA, bodovi, datum, false);
    }

    @Test
    void rangJeBodoviOpadajucePaDatumPrijave() {
        // Mockup D05-04: Bešić i Čaušević imaju 44,25; ranije predata prijava (1.9.) je ispred.
        when(listaDao.findByGodina(AG)).thenReturn(List.of(
                naListi(1, "44.25", LocalDate.of(2026, 9, 8)),
                naListi(2, "48.50", LocalDate.of(2026, 9, 2)),
                naListi(3, "44.25", LocalDate.of(2026, 9, 1)),
                naListi(4, "46.00", LocalDate.of(2026, 9, 5))));

        List<RedListeCekanja> lista = servis.getLista(AG).naListi();

        assertEquals(List.of(2L, 4L, 3L, 1L), lista.stream().map(RedListeCekanja::prijavaId).toList());
        assertEquals(List.of(1, 2, 3, 4), lista.stream().map(RedListeCekanja::rang).toList());
    }

    @Test
    void bezBodovaIBezDatumaIduNaKraj() {
        when(listaDao.findByGodina(AG)).thenReturn(List.of(
                naListi(1, null, LocalDate.of(2026, 9, 1)),
                naListi(2, "30", null),
                naListi(3, "30", LocalDate.of(2026, 9, 10)),
                naListi(4, "10", LocalDate.of(2026, 9, 1))));

        List<RedListeCekanja> lista = servis.getLista(AG).naListi();

        assertEquals(List.of(3L, 2L, 4L, 1L), lista.stream().map(RedListeCekanja::prijavaId).toList());
    }

    @Test
    void redoviSeDijelePoTabovima() {
        RedListeCekanja primljen = red(5, "A", Spol.M, StatusPrijave.PRIMLJEN, "40", null, true);
        RedListeCekanja iseljen = red(6, "B", Spol.M, StatusPrijave.ISELJEN, "39", null, true);
        RedListeCekanja odbijen = red(7, "C", Spol.Z, StatusPrijave.ODBIJEN, null, null, false);
        when(listaDao.findByGodina(AG)).thenReturn(List.of(primljen, naListi(1, "20", null), iseljen, odbijen,
                red(8, "D", Spol.M, StatusPrijave.LISTA_CEKANJA, "50", null, false)));

        ListaCekanja l = servis.getLista(AG);

        assertEquals(List.of(8L, 1L), l.naListi().stream().map(RedListeCekanja::prijavaId).toList());
        assertEquals(List.of(primljen, iseljen), l.primljeniNaknadno());
        assertEquals(List.of(odbijen), l.odbijeni());
        assertEquals(1, l.naListi(Spol.M));
        assertEquals(1, l.naListi(Spol.Z));
        assertEquals(0, l.primljeniNaknadno().getFirst().rang());
    }

    @Test
    void primiMijenjaStatusPaZaduzujeUIstojTransakciji() {
        when(sobaService.getSoba(20L)).thenReturn(Optional.of(soba(20L, "20")));
        when(smjestajService.zaduzi(7L, 20L, DATUM, "2745", "napomena")).thenReturn(100L);

        Long id = servis.primi(7L, 20L, DATUM, "2745", "napomena");

        assertEquals(100L, id);
        InOrder redoslijed = inOrder(tx, prijavaService, smjestajService);
        redoslijed.verify(tx).inTransaction(any(java.util.function.Supplier.class));
        redoslijed.verify(prijavaService).primiSaListe(7L, "Primljen naknadno sa liste čekanja, soba 20");
        redoslijed.verify(smjestajService).zaduzi(7L, 20L, DATUM, "2745", "napomena");
    }

    @Test
    void greskaZaduzenjaIzlaziIzTransakcije() {
        // Izuzetak mora proći kroz tx.inTransaction da bi TransactionManager vratio i promjenu statusa.
        when(sobaService.getSoba(20L)).thenReturn(Optional.of(soba(20L, "20")));
        PoslovnoPraviloException puna = new PoslovnoPraviloException("Soba 20 je puna (3/3).");
        when(smjestajService.zaduzi(anyLong(), anyLong(), any(), any(), any())).thenThrow(puna);

        PoslovnoPraviloException e = assertThrows(PoslovnoPraviloException.class,
                () -> servis.primi(7L, 20L, DATUM, null, null));

        assertSame(puna, e);
    }

    @Test
    void primiBezSobeIliDatumaNeDiraPrijavu() {
        assertThrows(ValidacijaException.class, () -> servis.primi(7L, null, DATUM, null, null));
        assertThrows(ValidacijaException.class, () -> servis.primi(7L, 20L, null, null, null));

        verify(prijavaService, never()).primiSaListe(anyLong(), any());
        verify(smjestajService, never()).zaduzi(anyLong(), anyLong(), any(), any(), any());
    }

    @Test
    void neNaListiSeNeZaduzuje() {
        when(sobaService.getSoba(20L)).thenReturn(Optional.of(soba(20L, "20")));
        doThrow(new PoslovnoPraviloException("Student nije na listi čekanja (status: odbijen)."))
                .when(prijavaService).primiSaListe(anyLong(), anyString());

        assertThrows(PoslovnoPraviloException.class, () -> servis.primi(7L, 20L, DATUM, null, null));
        verify(smjestajService, never()).zaduzi(anyLong(), anyLong(), any(), any(), any());
    }

    @Test
    void odbijIdeKrozPrijavaService() {
        servis.odbij(7L, "nepotpuna dokumentacija");

        verify(prijavaService).odbij(7L, "nepotpuna dokumentacija");
    }

    @Test
    void bodoviSeMijenjajuSamoNaListi() {
        Prijava p = new Prijava();
        p.setStatus(StatusPrijave.PRIMLJEN);
        when(prijavaService.getPrijava(7L)).thenReturn(p);

        assertThrows(PoslovnoPraviloException.class, () -> servis.izmijeniBodove(7L, BigDecimal.TEN));
        verify(prijavaService, never()).izmijeniBodove(anyLong(), any());

        p.setStatus(StatusPrijave.LISTA_CEKANJA);
        servis.izmijeniBodove(7L, BigDecimal.TEN);
        verify(prijavaService).izmijeniBodove(7L, BigDecimal.TEN);
    }

    @Test
    void slobodneSobePoSpolu() {
        List<PopunjenostSobe> zenske = List.of(new PopunjenostSobe(soba(20L, "20"), 2));
        when(sobaService.getSlobodneSobe(TipSobe.ZENSKA)).thenReturn(zenske);

        assertEquals(zenske, servis.getSlobodneSobe(Spol.Z));
        verify(sobaService, never()).getPopunjenost(any(SobaFilter.class));
        assertEquals(TipSobe.MUSKA, ListaCekanjaService.tipZa(Spol.M));
    }

    static Soba soba(Long id, String broj) {
        return new Soba(id, broj, 2, 3, TipSobe.ZENSKA, StatusSobe.AKTIVNA, null);
    }
}
