package ba.sczenica.esekretar.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ba.sczenica.esekretar.dao.PrijavaDao;
import ba.sczenica.esekretar.dao.PrijavaStatusHistorijaDao;
import ba.sczenica.esekretar.model.Prijava;
import ba.sczenica.esekretar.model.PrijavaStatusHistorija;
import ba.sczenica.esekretar.model.StatusPrijave;
import ba.sczenica.esekretar.util.TransactionManager;
import java.math.BigDecimal;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class PrijavaServiceTest {

    @Mock
    private PrijavaDao prijavaDao;
    @Mock
    private PrijavaStatusHistorijaDao historijaDao;
    @Mock
    private TransactionManager tx;

    private PrijavaService servis;

    @BeforeEach
    void setUp() {
        TxMock.izvrsava(tx);
        servis = new PrijavaService(prijavaDao, historijaDao, tx, () -> 1L);
    }

    static Prijava prijava() {
        Prijava p = new Prijava();
        p.setStudentId(10L);
        p.setAkademskaGodinaId(1L);
        p.setFakultet("Fakultet za metalurgiju i materijale");
        p.setGodinaStudijaCiklus("III");
        p.setTrajanjeStudija(4);
        p.setGodinaUpisa(2024);
        p.setBrojUgovora("09-130-820-312/26");
        p.setBrojKartice("2691");
        p.setLjekarskoUvjerenje(true);
        return p;
    }

    @Test
    void kreirajJePrijavljenIPiseHistoriju() {
        when(prijavaDao.insert(any())).thenReturn(50L);
        Prijava p = prijava();
        p.setStatus(StatusPrijave.PRIMLJEN);

        assertEquals(50L, servis.kreiraj(p));

        assertEquals(StatusPrijave.PRIJAVLJEN, p.getStatus(), "nova prijava je uvijek PRIJAVLJEN");
        ArgumentCaptor<PrijavaStatusHistorija> h = ArgumentCaptor.forClass(PrijavaStatusHistorija.class);
        verify(historijaDao).insert(h.capture());
        assertEquals(50L, h.getValue().getPrijavaId());
        assertNull(h.getValue().getStariStatus());
        assertEquals(StatusPrijave.PRIJAVLJEN, h.getValue().getNoviStatus());
        assertEquals(1L, h.getValue().getKorisnikId());
        assertEquals("Fakultet za metalurgiju i materijale", p.getFakultet(), "slobodan unos fakulteta");
    }

    /** TC-FR06-02 */
    @Test
    void jednaPrijavaPoStudentuUAg() {
        when(prijavaDao.findByStudentAndGodina(10L, 1L)).thenReturn(Optional.of(new Prijava()));
        assertThrows(PoslovnoPraviloException.class, () -> servis.kreiraj(prijava()));
        verify(prijavaDao, never()).insert(any());
    }

    /** TC-FR06-03 */
    @Test
    void brojUgovoraJedinstvenUAg() {
        when(prijavaDao.existsBrojUgovora(1L, "09-130-820-312/26", null)).thenReturn(true);
        ValidacijaException e = assertThrows(ValidacijaException.class, () -> servis.kreiraj(prijava()));
        assertTrue(e.getGreske().containsKey("brojUgovora"));
        verify(prijavaDao, never()).insert(any());
    }

    /** TC-FR06-04 */
    @Test
    void trajanjeIGodinaUpisaUGranicama() {
        Prijava p = prijava();
        p.setTrajanjeStudija(9);
        p.setGodinaUpisa(1985);
        p.setBodovi(new BigDecimal("-1"));
        ValidacijaException e = assertThrows(ValidacijaException.class, () -> servis.kreiraj(p));
        assertTrue(e.getGreske().keySet().containsAll(java.util.List.of("trajanjeStudija", "godinaUpisa", "bodovi")));
    }

    @Test
    void izmjenaPreskaceSvojUgovorINeDiraStatus() {
        Prijava postojeca = prijava();
        postojeca.setId(50L);
        postojeca.setStatus(StatusPrijave.LISTA_CEKANJA);
        when(prijavaDao.findById(50L)).thenReturn(Optional.of(postojeca));
        Prijava izmjena = prijava();
        izmjena.setId(50L);
        izmjena.setAkademskaGodinaId(null);

        servis.izmijeni(izmjena);

        verify(prijavaDao).existsBrojUgovora(1L, "09-130-820-312/26", 50L);
        verify(prijavaDao).update(izmjena);
        verify(prijavaDao, never()).updateStatus(anyLong(), any());
    }

    @Test
    void promjenaStatusaPoDijagramuSHistorijom() {
        Prijava p = prijava();
        p.setId(50L);
        when(prijavaDao.findById(50L)).thenReturn(Optional.of(p));

        servis.promijeniStatus(50L, StatusPrijave.LISTA_CEKANJA, " bodovi 41,50 ");

        verify(prijavaDao).updateStatus(50L, StatusPrijave.LISTA_CEKANJA);
        ArgumentCaptor<PrijavaStatusHistorija> h = ArgumentCaptor.forClass(PrijavaStatusHistorija.class);
        verify(historijaDao).insert(h.capture());
        assertEquals(StatusPrijave.PRIJAVLJEN, h.getValue().getStariStatus());
        assertEquals("bodovi 41,50", h.getValue().getNapomena());
    }

    @Test
    void nedozvoljenPrelazSeOdbija() {
        Prijava p = prijava();
        p.setId(50L);
        p.setStatus(StatusPrijave.ODBIJEN);
        when(prijavaDao.findById(50L)).thenReturn(Optional.of(p));

        NedozvoljenPrelazStatusaException e = assertThrows(NedozvoljenPrelazStatusaException.class,
                () -> servis.promijeniStatus(50L, StatusPrijave.PRIMLJEN, null));

        assertEquals("Prijava sa statusom „odbijen“ ne može preći u „primljen“.", e.getMessage());
        verify(prijavaDao, never()).updateStatus(anyLong(), any());
        verify(historijaDao, never()).insert(any());
    }

    // --- M-03 lista čekanja ---

    private Prijava uBazi(long id, StatusPrijave status) {
        Prijava p = prijava();
        p.setId(id);
        p.setStatus(status);
        when(prijavaDao.findById(id)).thenReturn(Optional.of(p));
        return p;
    }

    @Test
    void staviNaListuUpisujeBodoveUHistoriju() {
        uBazi(60L, StatusPrijave.PRIJAVLJEN).setBodovi(new BigDecimal("41.5"));

        servis.staviNaListuCekanja(60L);

        verify(prijavaDao).updateStatus(60L, StatusPrijave.LISTA_CEKANJA);
        ArgumentCaptor<PrijavaStatusHistorija> h = ArgumentCaptor.forClass(PrijavaStatusHistorija.class);
        verify(historijaDao).insert(h.capture());
        assertEquals("bodovi 41,50", h.getValue().getNapomena());
    }

    @Test
    void naListuMozeSamoPrijavljen() {
        uBazi(61L, StatusPrijave.PRIMLJEN);

        assertThrows(NedozvoljenPrelazStatusaException.class, () -> servis.staviNaListuCekanja(61L));
        verify(prijavaDao, never()).updateStatus(anyLong(), any());
    }

    @Test
    void odbijanjeTraziRazlog() {
        ValidacijaException e = assertThrows(ValidacijaException.class, () -> servis.odbij(62L, "   "));

        assertEquals("Razlog odbijanja je obavezan.", e.getGreske().get("razlog"));
        verify(prijavaDao, never()).updateStatus(anyLong(), any());
        verify(prijavaDao, never()).updateRazlogOdbijanja(anyLong(), any());
    }

    @Test
    void predugRazlogSeOdbija() {
        assertThrows(ValidacijaException.class, () -> servis.odbij(62L, "x".repeat(501)));
    }

    @Test
    void odbijanjeSaListeSnimaRazlogIHistoriju() {
        uBazi(63L, StatusPrijave.LISTA_CEKANJA);

        servis.odbij(63L, "  nepotpuna dokumentacija ");

        verify(prijavaDao).updateStatus(63L, StatusPrijave.ODBIJEN);
        verify(prijavaDao).updateRazlogOdbijanja(63L, "nepotpuna dokumentacija");
        ArgumentCaptor<PrijavaStatusHistorija> h = ArgumentCaptor.forClass(PrijavaStatusHistorija.class);
        verify(historijaDao).insert(h.capture());
        assertEquals(StatusPrijave.LISTA_CEKANJA, h.getValue().getStariStatus());
        assertEquals("nepotpuna dokumentacija", h.getValue().getNapomena());
    }

    @Test
    void primljenSeNeMozeOdbiti() {
        uBazi(64L, StatusPrijave.PRIMLJEN);

        assertThrows(NedozvoljenPrelazStatusaException.class, () -> servis.odbij(64L, "kasno"));
        verify(prijavaDao, never()).updateRazlogOdbijanja(anyLong(), any());
    }

    @Test
    void primiSaListePostavljaNaknadnoIPrimljen() {
        uBazi(65L, StatusPrijave.LISTA_CEKANJA);

        servis.primiSaListe(65L, "soba 20");

        verify(prijavaDao).oznaciPrimljenNaknadno(65L);
        verify(prijavaDao).updateStatus(65L, StatusPrijave.PRIMLJEN);
    }

    @Test
    void primiSaListeSamoAkoJeNaListi() {
        uBazi(66L, StatusPrijave.PRIJAVLJEN);

        assertThrows(PoslovnoPraviloException.class, () -> servis.primiSaListe(66L, null));
        verify(prijavaDao, never()).oznaciPrimljenNaknadno(anyLong());
        verify(prijavaDao, never()).updateStatus(anyLong(), any());
    }

    @Test
    void bodoviSeZaokruzujuNaDvijeDecimale() {
        uBazi(67L, StatusPrijave.LISTA_CEKANJA);

        servis.izmijeniBodove(67L, new BigDecimal("39.755"));

        verify(prijavaDao).updateBodovi(67L, new BigDecimal("39.76"));
    }

    @Test
    void negativniBodoviSeOdbijaju() {
        assertThrows(ValidacijaException.class, () -> servis.izmijeniBodove(67L, new BigDecimal("-1")));
        verify(prijavaDao, never()).updateBodovi(anyLong(), any());
    }
}
