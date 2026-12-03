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
}
