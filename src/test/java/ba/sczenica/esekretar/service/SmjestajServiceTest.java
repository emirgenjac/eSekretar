package ba.sczenica.esekretar.service;

import ba.sczenica.esekretar.dao.AkademskaGodinaDao;
import ba.sczenica.esekretar.dao.SmjestajDao;
import ba.sczenica.esekretar.dao.SobaDao;
import ba.sczenica.esekretar.model.AkademskaGodina;
import ba.sczenica.esekretar.model.KandidatZaSmjestaj;
import ba.sczenica.esekretar.model.PopunjenostSobe;
import ba.sczenica.esekretar.model.Prijava;
import ba.sczenica.esekretar.model.RazlogRazduzenja;
import ba.sczenica.esekretar.model.Smjestaj;
import ba.sczenica.esekretar.model.Soba;
import ba.sczenica.esekretar.model.Spol;
import ba.sczenica.esekretar.model.StatusPrijave;
import ba.sczenica.esekretar.model.StatusSobe;
import ba.sczenica.esekretar.model.TipSobe;
import ba.sczenica.esekretar.util.TransactionManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** N-03: pravila zaduženja, premještaja i razduženja (kapacitet, tip, datumi, status prijave). */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class SmjestajServiceTest {

    static final long PRIJAVA = 7L;
    static final long AG = 3L;
    static final LocalDate OD = LocalDate.of(2026, 10, 1);
    static final LocalDate DO = LocalDate.of(2027, 7, 15);

    @Mock SmjestajDao smjestajDao;
    @Mock SobaDao sobaDao;
    @Mock AkademskaGodinaDao godinaDao;
    @Mock PrijavaService prijavaService;
    @Mock TransactionManager tx;

    SmjestajService servis;
    Prijava prijava;

    @BeforeEach
    void setUp() {
        TxMock.izvrsava(tx);
        servis = servisNaDan(DO);

        prijava = new Prijava();
        prijava.setId(PRIJAVA);
        prijava.setAkademskaGodinaId(AG);
        prijava.setStatus(StatusPrijave.PRIJAVLJEN);
        when(prijavaService.getPrijava(PRIJAVA)).thenReturn(prijava);
        when(prijavaService.zakljucajZaIzmjenu(PRIJAVA)).thenReturn(prijava);

        AkademskaGodina ag = new AkademskaGodina("2026/2027", OD, DO);
        ag.setId(AG);
        when(godinaDao.findById(AG)).thenReturn(Optional.of(ag));
        when(smjestajDao.findSpolStudenta(PRIJAVA)).thenReturn(Optional.of(Spol.M));
        when(smjestajDao.findSpoloviStanara(any())).thenReturn(List.of());
        when(smjestajDao.findAktivni(PRIJAVA)).thenReturn(Optional.empty());
        when(smjestajDao.insert(any())).thenReturn(100L);
    }

    /** Servis kojem je "danas" zadati dan. */
    SmjestajService servisNaDan(LocalDate danas) {
        Clock sat = Clock.fixed(danas.atStartOfDay(ZoneId.systemDefault()).toInstant(), ZoneId.systemDefault());
        return new SmjestajService(smjestajDao, sobaDao, godinaDao, prijavaService, tx, () -> 42L,
                Audit.NISTA, sat);
    }

    static Soba soba(long id, String broj, int kapacitet, TipSobe tip, StatusSobe status) {
        return new Soba(id, broj, 1, kapacitet, tip, status, null);
    }

    void sobaU(long id, String broj, int kapacitet, TipSobe tip, StatusSobe status, int zauzeto) {
        Soba s = soba(id, broj, kapacitet, tip, status);
        when(sobaDao.zakljucajZaIzmjenu(id)).thenReturn(s);
        when(sobaDao.findById(id)).thenReturn(Optional.of(s));
        when(smjestajDao.brojAktivnih(id)).thenReturn(zauzeto);
    }

    static Smjestaj aktivan(long id, long sobaId, LocalDate od) {
        Smjestaj s = new Smjestaj(PRIJAVA, sobaId, od, null, null);
        s.setId(id);
        return s;
    }

    @Nested
    class Zaduzenje {

        /** TC-FR09-08 */
        @Test
        void prijavljenSeZaduziIPostajePrimljen() {
            sobaU(19L, "19", 3, TipSobe.MUSKA, StatusSobe.AKTIVNA, 2);

            Long id = servis.zaduzi(PRIJAVA, 19L, LocalDate.of(2026, 11, 5), null, "  dolazi kasnije ");

            assertEquals(100L, id);
            ArgumentCaptor<Smjestaj> c = ArgumentCaptor.forClass(Smjestaj.class);
            InOrder redoslijed = inOrder(sobaDao, smjestajDao, prijavaService);
            redoslijed.verify(sobaDao).zakljucajZaIzmjenu(19L);
            redoslijed.verify(smjestajDao).brojAktivnih(19L);
            redoslijed.verify(smjestajDao).insert(c.capture());
            redoslijed.verify(prijavaService).promijeniStatus(PRIJAVA, StatusPrijave.PRIMLJEN, "Zaduženje sobe 19");
            assertEquals(19L, c.getValue().getSobaId());
            assertEquals(LocalDate.of(2026, 11, 5), c.getValue().getDatumZaduzenja());
            assertEquals("dolazi kasnije", c.getValue().getNapomena());
            assertEquals(42L, c.getValue().getKorisnikId());
            assertNull(c.getValue().getDatumRazduzenja());
            verify(tx).inTransaction(any(Supplier.class));
        }

        @Test
        void primljenBezSmjestajaSeZaduziBezPromjeneStatusa() {
            prijava.setStatus(StatusPrijave.PRIMLJEN);
            sobaU(19L, "19", 3, TipSobe.MUSKA, StatusSobe.AKTIVNA, 0);

            servis.zaduzi(PRIJAVA, 19L, OD);

            verify(smjestajDao).insert(any());
            verify(prijavaService, never()).promijeniStatus(anyLong(), any(), any());
        }

        @Test
        void karticaSeSnimaNaPrijavu() {
            prijava.setBrojKartice("100");
            sobaU(19L, "19", 3, TipSobe.MUSKA, StatusSobe.AKTIVNA, 0);

            servis.zaduzi(PRIJAVA, 19L, OD, " 2691 ", null);

            verify(prijavaService).izmijeni(prijava);
            assertEquals("2691", prijava.getBrojKartice());
        }

        @Test
        void istaKarticaSeNeSnimaPonovo() {
            prijava.setBrojKartice("2691");
            sobaU(19L, "19", 3, TipSobe.MUSKA, StatusSobe.AKTIVNA, 0);

            servis.zaduzi(PRIJAVA, 19L, OD, "2691", null);

            verify(prijavaService, never()).izmijeni(any());
        }

        /** TC-FR09-01 */
        @Test
        void punaSobaSeOdbija() {
            sobaU(19L, "19", 3, TipSobe.MUSKA, StatusSobe.AKTIVNA, 3);

            PoslovnoPraviloException e = assertThrows(PoslovnoPraviloException.class,
                    () -> servis.zaduzi(PRIJAVA, 19L, OD));

            assertTrue(e.getMessage().contains("puna"));
            verify(smjestajDao, never()).insert(any());
            verify(prijavaService, never()).promijeniStatus(anyLong(), any(), any());
        }

        @Test
        void praznaSobaPrimaObaSpola() {
            sobaU(20L, "20", 3, TipSobe.ZENSKA, StatusSobe.AKTIVNA, 0);

            servis.zaduzi(PRIJAVA, 20L, OD);

            verify(smjestajDao).insert(any());
        }

        @Test
        void sobaSaDrugimSpolomSeOdbija() {
            sobaU(20L, "20", 3, TipSobe.ZENSKA, StatusSobe.AKTIVNA, 1);
            when(smjestajDao.findSpoloviStanara(20L)).thenReturn(List.of(Spol.Z));

            PoslovnoPraviloException e = assertThrows(PoslovnoPraviloException.class,
                    () -> servis.zaduzi(PRIJAVA, 20L, OD));

            assertTrue(e.getMessage().contains("drugog spola"));
            verify(smjestajDao, never()).insert(any());
        }

        @ParameterizedTest
        @EnumSource(value = StatusSobe.class, names = {"NEAKTIVNA", "RENOVIRANJE"})
        void sobaVanUpotrebeSeOdbija(StatusSobe status) {
            sobaU(19L, "19", 3, TipSobe.MUSKA, status, 0);

            assertThrows(PoslovnoPraviloException.class, () -> servis.zaduzi(PRIJAVA, 19L, OD));
            verify(smjestajDao, never()).insert(any());
        }

        @ParameterizedTest
        @EnumSource(value = StatusPrijave.class, names = {"LISTA_CEKANJA", "ODBIJEN", "ISELJEN"})
        void samoPrijavljenIPrimljenSeZaduzuju(StatusPrijave status) {
            prijava.setStatus(status);
            sobaU(19L, "19", 3, TipSobe.MUSKA, StatusSobe.AKTIVNA, 0);

            assertThrows(PoslovnoPraviloException.class, () -> servis.zaduzi(PRIJAVA, 19L, OD));
            verify(smjestajDao, never()).insert(any());
        }

        @Test
        void vecZaduzenSeNeZaduzujePonovo() {
            prijava.setStatus(StatusPrijave.PRIMLJEN);
            when(smjestajDao.findAktivni(PRIJAVA)).thenReturn(Optional.of(aktivan(5L, 12L, OD)));
            sobaU(12L, "12", 3, TipSobe.MUSKA, StatusSobe.AKTIVNA, 1);
            sobaU(19L, "19", 3, TipSobe.MUSKA, StatusSobe.AKTIVNA, 0);

            PoslovnoPraviloException e = assertThrows(PoslovnoPraviloException.class,
                    () -> servis.zaduzi(PRIJAVA, 19L, OD));

            assertTrue(e.getMessage().contains("sobi 12"));
            verify(smjestajDao, never()).insert(any());
        }

        /** TC-FR09-07 */
        @Test
        void datumMoraBitiUPerioduAg() {
            sobaU(19L, "19", 3, TipSobe.MUSKA, StatusSobe.AKTIVNA, 0);

            assertThrows(ValidacijaException.class, () -> servis.zaduzi(PRIJAVA, 19L, LocalDate.of(2026, 9, 20)));
            assertThrows(ValidacijaException.class,
                    () -> servis.zaduzi(PRIJAVA, 19L, LocalDate.of(2027, 7, 20)));
            assertThrows(ValidacijaException.class, () -> servis.zaduzi(PRIJAVA, 19L, null));
            servis.zaduzi(PRIJAVA, 19L, DO);
            verify(smjestajDao).insert(any());
        }

        @Test
        void sobaJeObavezna() {
            assertThrows(ValidacijaException.class, () -> servis.zaduzi(PRIJAVA, null, OD));
        }

        @Test
        void predugaNapomenaSeOdbija() {
            sobaU(19L, "19", 3, TipSobe.MUSKA, StatusSobe.AKTIVNA, 0);

            assertThrows(ValidacijaException.class,
                    () -> servis.zaduzi(PRIJAVA, 19L, OD, null, "x".repeat(501)));
        }
    }

    @Nested
    class Premjestaj {

        @BeforeEach
        void zaduzen() {
            prijava.setStatus(StatusPrijave.PRIMLJEN);
            when(smjestajDao.findAktivni(PRIJAVA)).thenReturn(Optional.of(aktivan(5L, 19L, OD)));
            sobaU(19L, "19", 3, TipSobe.MUSKA, StatusSobe.AKTIVNA, 2);
            sobaU(12L, "12", 2, TipSobe.MUSKA, StatusSobe.AKTIVNA, 1);
        }

        @Test
        void stariSeZatvaraINoviOtvaraIstogDatuma() {
            LocalDate dan = LocalDate.of(2027, 2, 12);

            servis.premjesti(PRIJAVA, 12L, dan);

            InOrder redoslijed = inOrder(smjestajDao);
            redoslijed.verify(smjestajDao).razduzi(5L, dan, RazlogRazduzenja.PREMJESTAJ);
            ArgumentCaptor<Smjestaj> c = ArgumentCaptor.forClass(Smjestaj.class);
            redoslijed.verify(smjestajDao).insert(c.capture());
            assertEquals(12L, c.getValue().getSobaId());
            assertEquals(dan, c.getValue().getDatumZaduzenja());
            verify(prijavaService, never()).promijeniStatus(anyLong(), any(), any());
        }

        @Test
        void sobeSeZakljucavajuOdManjegId() {
            servis.premjesti(PRIJAVA, 12L, OD.plusDays(10));

            InOrder redoslijed = inOrder(sobaDao);
            redoslijed.verify(sobaDao).zakljucajZaIzmjenu(12L);
            redoslijed.verify(sobaDao).zakljucajZaIzmjenu(19L);
        }

        @Test
        void punaNovaSobaSeOdbijaIStariOstaje() {
            when(smjestajDao.brojAktivnih(12L)).thenReturn(2);

            assertThrows(PoslovnoPraviloException.class, () -> servis.premjesti(PRIJAVA, 12L, OD.plusDays(10)));
            verify(smjestajDao, never()).razduzi(anyLong(), any(), any());
            verify(smjestajDao, never()).insert(any());
        }

        @Test
        void praznaSobaDrugogStarogTipaSePrima() {
            sobaU(30L, "30", 2, TipSobe.ZENSKA, StatusSobe.AKTIVNA, 0);

            servis.premjesti(PRIJAVA, 30L, OD.plusDays(10));

            verify(smjestajDao).razduzi(anyLong(), any(), any());
            verify(smjestajDao).insert(any());
        }

        @Test
        void sobaSaDrugimSpolomSeOdbija() {
            sobaU(30L, "30", 2, TipSobe.ZENSKA, StatusSobe.AKTIVNA, 1);
            when(smjestajDao.findSpoloviStanara(30L)).thenReturn(List.of(Spol.Z));

            assertThrows(PoslovnoPraviloException.class, () -> servis.premjesti(PRIJAVA, 30L, OD.plusDays(10)));
            verify(smjestajDao, never()).razduzi(anyLong(), any(), any());
        }

        @Test
        void istaSobaSeOdbija() {
            assertThrows(ValidacijaException.class, () -> servis.premjesti(PRIJAVA, 19L, OD.plusDays(10)));
        }

        @Test
        void datumNeMozeBitiPrijeZaduzenja() {
            when(smjestajDao.findAktivni(PRIJAVA)).thenReturn(Optional.of(aktivan(5L, 19L, OD.plusDays(30))));

            assertThrows(ValidacijaException.class, () -> servis.premjesti(PRIJAVA, 12L, OD.plusDays(29)));
            verify(smjestajDao, never()).razduzi(anyLong(), any(), any());
        }

        /** Bug 19: premještaj se ne unosi unaprijed. */
        @Test
        void datumPremjestajaNeMozeBitiUBuducnosti() {
            LocalDate danas = LocalDate.of(2026, 12, 15);
            servis = servisNaDan(danas);

            ValidacijaException e = assertThrows(ValidacijaException.class,
                    () -> servis.premjesti(PRIJAVA, 12L, danas.plusDays(1)));
            assertTrue(e.getMessage().contains("15.12.2026."));
            verify(smjestajDao, never()).razduzi(anyLong(), any(), any());
            verify(smjestajDao, never()).insert(any());
        }

        @Test
        void premjestajNaDanasnjiDanProlazi() {
            LocalDate danas = LocalDate.of(2026, 12, 15);
            servis = servisNaDan(danas);

            servis.premjesti(PRIJAVA, 12L, danas);

            verify(smjestajDao).razduzi(anyLong(), eq(danas), eq(RazlogRazduzenja.PREMJESTAJ));
        }

        @Test
        void bezAktivnogSmjestajaNemaPremjestaja() {
            when(smjestajDao.findAktivni(PRIJAVA)).thenReturn(Optional.empty());

            assertThrows(PoslovnoPraviloException.class, () -> servis.premjesti(PRIJAVA, 12L, OD));
        }
    }

    @Nested
    class Razduzenje {

        @BeforeEach
        void zaduzen() {
            prijava.setStatus(StatusPrijave.PRIMLJEN);
            when(smjestajDao.findAktivni(PRIJAVA)).thenReturn(Optional.of(aktivan(5L, 19L, OD)));
        }

        @ParameterizedTest
        @EnumSource(value = RazlogRazduzenja.class, names = {"ISELJENJE", "KRAJ_GODINE", "OSTALO"})
        void zatvaraSmjestajIPrijavaPostajeIseljen(RazlogRazduzenja razlog) {
            servis.razduzi(PRIJAVA, DO, razlog);

            InOrder redoslijed = inOrder(smjestajDao, prijavaService);
            redoslijed.verify(smjestajDao).razduzi(5L, DO, razlog);
            redoslijed.verify(prijavaService).promijeniStatus(eq(PRIJAVA), eq(StatusPrijave.ISELJEN), any());
        }

        /** BUGOVI.md 11: prijava se zaključa prije čitanja aktivnog smještaja (uplata iste prijave čeka). */
        @Test
        void zakljucavaPrijavuPrijeRazduzenja() {
            servis.razduzi(PRIJAVA, DO, RazlogRazduzenja.ISELJENJE);

            InOrder redoslijed = inOrder(prijavaService, smjestajDao);
            redoslijed.verify(prijavaService).zakljucajZaIzmjenu(PRIJAVA);
            redoslijed.verify(smjestajDao).findAktivni(PRIJAVA);
            redoslijed.verify(smjestajDao).razduzi(5L, DO, RazlogRazduzenja.ISELJENJE);
        }

        @Test
        void napomenaIdeUHistorijuStatusa() {
            servis.razduzi(PRIJAVA, LocalDate.of(2027, 2, 1), RazlogRazduzenja.ISELJENJE, " napustio studij ");

            verify(prijavaService).promijeniStatus(PRIJAVA, StatusPrijave.ISELJEN,
                    "Razduženje (iseljenje): napustio studij");
        }

        @Test
        void premjestajNijeRazlogZaRazduzenje() {
            assertThrows(ValidacijaException.class,
                    () -> servis.razduzi(PRIJAVA, DO, RazlogRazduzenja.PREMJESTAJ));
            verify(smjestajDao, never()).razduzi(anyLong(), any(), any());
        }

        @Test
        void razlogJeObavezan() {
            assertThrows(ValidacijaException.class, () -> servis.razduzi(PRIJAVA, DO, null));
        }

        @Test
        void datumNeMozeBitiPrijeZaduzenja() {
            ValidacijaException e = assertThrows(ValidacijaException.class,
                    () -> servis.razduzi(PRIJAVA, OD.minusDays(1), RazlogRazduzenja.ISELJENJE));
            assertTrue(e.getMessage().contains("01.10.2026."));
            verify(smjestajDao, never()).razduzi(anyLong(), any(), any());
        }

        @Test
        void datumNeMozeBitiPoslijeKrajaAg() {
            assertThrows(ValidacijaException.class,
                    () -> servis.razduzi(PRIJAVA, DO.plusDays(1), RazlogRazduzenja.KRAJ_GODINE));
        }

        /** Bug 19: razduženje se unosi samo na dan stvarnog iseljenja, ne unaprijed. */
        @Test
        void datumNeMozeBitiUBuducnosti() {
            LocalDate danas = LocalDate.of(2026, 12, 15);
            servis = servisNaDan(danas);

            ValidacijaException e = assertThrows(ValidacijaException.class,
                    () -> servis.razduzi(PRIJAVA, danas.plusDays(1), RazlogRazduzenja.ISELJENJE));
            assertTrue(e.getMessage().contains("poslije današnjeg"));
            assertTrue(e.getMessage().contains("15.12.2026."));
            verify(smjestajDao, never()).razduzi(anyLong(), any(), any());
            verify(prijavaService, never()).promijeniStatus(anyLong(), any(), any());
        }

        @Test
        void razduzenjeNaDanasnjiDanProlazi() {
            LocalDate danas = LocalDate.of(2026, 12, 15);
            servis = servisNaDan(danas);

            servis.razduzi(PRIJAVA, danas, RazlogRazduzenja.ISELJENJE);

            verify(smjestajDao).razduzi(5L, danas, RazlogRazduzenja.ISELJENJE);
        }

        @Test
        void bezAktivnogSmjestajaNemaRazduzenja() {
            when(smjestajDao.findAktivni(PRIJAVA)).thenReturn(Optional.empty());

            assertThrows(PoslovnoPraviloException.class,
                    () -> servis.razduzi(PRIJAVA, DO, RazlogRazduzenja.ISELJENJE));
        }
    }

    @Nested
    class Kandidati {

        static final long SOBA = 19L;

        void popunjenost(int zauzeto, Spol stanari) {
            when(sobaDao.findPopunjenost(SOBA)).thenReturn(Optional.of(new PopunjenostSobe(
                    soba(SOBA, "19", 3, TipSobe.MUSKA, StatusSobe.AKTIVNA), zauzeto, stanari)));
        }

        static KandidatZaSmjestaj kandidat(long id, String prezime, String ime, Spol spol) {
            return new KandidatZaSmjestaj(id, ime, prezime, null, spol, StatusPrijave.PRIJAVLJEN, null, null, null);
        }

        /** Bug 13: u praznu "mušku" sobu može i studentica. */
        @Test
        void praznaSobaNudiObaSpolaPoPrezimenu() {
            popunjenost(0, null);
            when(smjestajDao.findKandidati(AG, Spol.M)).thenReturn(List.of(
                    kandidat(1, "Čolić", "Amar", Spol.M), kandidat(2, "Zukić", "Edin", Spol.M)));
            when(smjestajDao.findKandidati(AG, Spol.Z)).thenReturn(List.of(
                    kandidat(3, "Begić", "Lejla", Spol.Z), kandidat(4, "Šabić", "Ena", Spol.Z)));

            List<Long> ids = servis.getKandidati(AG, SOBA).stream().map(KandidatZaSmjestaj::prijavaId).toList();

            assertEquals(List.of(3L, 1L, 4L, 2L), ids);
        }

        @Test
        void sobaSaStanaricomNudiSamoStudentice() {
            popunjenost(1, Spol.Z);

            servis.getKandidati(AG, SOBA);

            verify(smjestajDao).findKandidati(AG, Spol.Z);
            verify(smjestajDao, never()).findKandidati(AG, Spol.M);
        }

        @Test
        void sobaSaObaSpolaNeNudiNikoga() {
            popunjenost(2, null);

            assertTrue(servis.getKandidati(AG, SOBA).isEmpty());
            verify(smjestajDao, never()).findKandidati(anyLong(), any());
        }

        @Test
        void obrisanaSobaJePoslovnaGreska() {
            when(sobaDao.findPopunjenost(SOBA)).thenReturn(Optional.empty());

            assertThrows(PoslovnoPraviloException.class, () -> servis.getKandidati(AG, SOBA));
        }
    }

    @Test
    void spolStudentaZaPremjestaj() {
        assertEquals(Spol.M, servis.getSpolStudenta(PRIJAVA));
        when(smjestajDao.findSpolStudenta(99L)).thenReturn(Optional.empty());
        assertThrows(PoslovnoPraviloException.class, () -> servis.getSpolStudenta(99L));
    }
}
