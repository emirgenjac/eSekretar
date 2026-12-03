package ba.sczenica.esekretar.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ba.sczenica.esekretar.dao.AkademskaGodinaDao;
import ba.sczenica.esekretar.dao.CijenaSmjestajaDao;
import ba.sczenica.esekretar.model.AkademskaGodina;
import ba.sczenica.esekretar.model.CijenaSmjestaja;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class CijenaServiceTest {

    private static final Clock DANAS = Clock.fixed(
            LocalDate.of(2026, 11, 29).atStartOfDay(ZoneId.systemDefault()).toInstant(), ZoneId.systemDefault());

    @Mock
    private CijenaSmjestajaDao cijenaDao;
    @Mock
    private AkademskaGodinaDao godinaDao;

    private CijenaService servis;
    private AkademskaGodina ag2526;
    private AkademskaGodina ag2627;
    private AkademskaGodina ag2728;

    @BeforeEach
    void setUp() {
        servis = new CijenaService(cijenaDao, godinaDao, () -> 7L, DANAS);
        ag2526 = godina(1L, 2025, false);
        ag2627 = godina(2L, 2026, true);
        ag2728 = godina(3L, 2027, false);
    }

    @Test
    void novaAgDobijaCijenu() {
        when(godinaDao.findById(3L)).thenReturn(Optional.of(ag2728));
        when(cijenaDao.findByGodina(3L)).thenReturn(Optional.empty());

        servis.postaviCijenu(3L, new BigDecimal("165"), LocalDate.of(2026, 9, 1), " 12/26 ");

        ArgumentCaptor<CijenaSmjestaja> c = ArgumentCaptor.forClass(CijenaSmjestaja.class);
        verify(cijenaDao).save(c.capture());
        assertEquals(new BigDecimal("165.00"), c.getValue().getIznos());
        assertEquals(3L, c.getValue().getAkademskaGodinaId());
        assertEquals("12/26", c.getValue().getBrojOdluke());
        assertEquals(7L, c.getValue().getKorisnikId());
    }

    @Test
    void cijenaAgUPripremiSeMozeMijenjati() {
        CijenaSmjestaja postojeca = cijena(3L, "165.00");
        postojeca.setId(30L);
        when(godinaDao.findById(3L)).thenReturn(Optional.of(ag2728));
        when(godinaDao.findAktivna()).thenReturn(Optional.of(ag2627));
        when(cijenaDao.findByGodina(3L)).thenReturn(Optional.of(postojeca));

        servis.postaviCijenu(3L, new BigDecimal("170.00"), null);

        verify(cijenaDao).save(postojeca);
        assertEquals(new BigDecimal("170.00"), postojeca.getIznos());
    }

    /** TC-FR04-03 */
    @Test
    void cijenaAktivneAgSeNeMijenja() {
        when(godinaDao.findById(2L)).thenReturn(Optional.of(ag2627));
        when(godinaDao.findAktivna()).thenReturn(Optional.of(ag2627));
        when(cijenaDao.findByGodina(2L)).thenReturn(Optional.of(cijena(2L, "165.00")));

        PoslovnoPraviloException e = assertThrows(PoslovnoPraviloException.class,
                () -> servis.postaviCijenu(2L, new BigDecimal("170.00"), null));

        assertTrue(e.getMessage().contains("aktivna"));
        verify(cijenaDao, never()).save(any());
    }

    @Test
    void cijenaZatvoreneAgSeNeMijenja() {
        when(godinaDao.findById(1L)).thenReturn(Optional.of(ag2526));
        when(godinaDao.findAktivna()).thenReturn(Optional.of(ag2627));
        when(cijenaDao.findByGodina(1L)).thenReturn(Optional.of(cijena(1L, "150.00")));

        assertThrows(PoslovnoPraviloException.class,
                () -> servis.postaviCijenu(1L, new BigDecimal("165.00"), null));
        verify(cijenaDao, never()).save(any());
    }

    @Test
    void zatvorenaAgBezCijeneSmijeDobitiCijenu() {
        when(godinaDao.findById(1L)).thenReturn(Optional.of(ag2526));
        when(cijenaDao.findByGodina(1L)).thenReturn(Optional.empty());

        servis.postaviCijenu(1L, new BigDecimal("150.00"), null);

        verify(cijenaDao).save(any());
    }

    /** TC-FR04-05 (dio 2): iznos mora biti veći od nule. */
    @Test
    void neispravanIznosSeOdbija() {
        assertEquals("Cijena mora biti veća od nule.",
                servis.validiraj(BigDecimal.ZERO, null, null).get("iznos"));
        assertEquals("Unesite cijenu.", servis.validiraj(null, null, null).get("iznos"));
        assertTrue(servis.validiraj(new BigDecimal("165.005"), null, null).containsKey("iznos"));
        assertTrue(servis.validiraj(new BigDecimal("1000000"), null, null).containsKey("iznos"));
        assertTrue(servis.validiraj(new BigDecimal("165.50"), null, null).isEmpty());

        assertThrows(ValidacijaException.class,
                () -> servis.postaviCijenu(3L, BigDecimal.ZERO, null));
        verify(cijenaDao, never()).save(any());
    }

    @Test
    void datumOdlukeNeMozeBitiUBuducnosti() {
        assertTrue(servis.validiraj(BigDecimal.TEN, LocalDate.of(2026, 11, 30), null).containsKey("datumOdluke"));
        assertTrue(servis.validiraj(BigDecimal.TEN, LocalDate.of(2026, 11, 29), null).isEmpty());
    }

    @Test
    void brojOdlukeNajvise50Znakova() {
        assertTrue(servis.validiraj(BigDecimal.TEN, null, "x".repeat(51)).containsKey("brojOdluke"));
        assertTrue(servis.validiraj(BigDecimal.TEN, null, "01-02-115/27").isEmpty());
    }

    /** TC-FR04-02: svaka AG računa po svojoj cijeni. */
    @Test
    void svakaAgImaSvojuCijenu() {
        when(cijenaDao.findByGodina(1L)).thenReturn(Optional.of(cijena(1L, "150.00")));
        when(cijenaDao.findByGodina(2L)).thenReturn(Optional.of(cijena(2L, "165.00")));

        assertEquals(new BigDecimal("150.00"), servis.getCijena(1L));
        assertEquals(new BigDecimal("165.00"), servis.getCijena(2L));
    }

    @Test
    void agBezCijeneBacaGresku() {
        when(cijenaDao.findByGodina(3L)).thenReturn(Optional.empty());
        assertThrows(PoslovnoPraviloException.class, () -> servis.getCijena(3L));
    }

    @Test
    void predlozenaCijenaJeZadnjaIliPocetna() {
        when(cijenaDao.findHistorija()).thenReturn(List.of());
        assertEquals(new BigDecimal("165.00"), servis.getPredlozenaCijena());

        when(cijenaDao.findHistorija()).thenReturn(List.of(cijena(3L, "170.00"), cijena(2L, "165.00")));
        assertEquals(new BigDecimal("170.00"), servis.getPredlozenaCijena());
    }

    static AkademskaGodina godina(Long id, int godinaPocetka, boolean aktivna) {
        AkademskaGodina g = new AkademskaGodina(godinaPocetka + "/" + (godinaPocetka + 1),
                LocalDate.of(godinaPocetka, 10, 1), LocalDate.of(godinaPocetka + 1, 7, 15));
        g.setId(id);
        g.setAktivna(aktivna);
        return g;
    }

    static CijenaSmjestaja cijena(Long godinaId, String iznos) {
        CijenaSmjestaja c = new CijenaSmjestaja();
        c.setAkademskaGodinaId(godinaId);
        c.setIznos(new BigDecimal(iznos));
        return c;
    }
}
