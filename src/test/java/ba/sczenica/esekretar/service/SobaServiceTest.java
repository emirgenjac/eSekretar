package ba.sczenica.esekretar.service;

import ba.sczenica.esekretar.dao.SobaDao;
import ba.sczenica.esekretar.model.PopunjenostSobe;
import ba.sczenica.esekretar.model.Soba;
import ba.sczenica.esekretar.model.SobaFilter;
import ba.sczenica.esekretar.model.Spol;
import ba.sczenica.esekretar.model.SobeSazetak;
import ba.sczenica.esekretar.model.StatusSobe;
import ba.sczenica.esekretar.model.TipSobe;
import ba.sczenica.esekretar.util.TransactionManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class SobaServiceTest {

    @Mock
    SobaDao sobaDao;
    @Mock
    TransactionManager tx;

    SobaService servis;

    @BeforeEach
    void setUp() {
        when(tx.inTransaction(any(Supplier.class))).thenAnswer(inv -> ((Supplier<?>) inv.getArgument(0)).get());
        org.mockito.Mockito.doAnswer(inv -> {
            ((Runnable) inv.getArgument(0)).run();
            return null;
        }).when(tx).inTransaction(any(Runnable.class));
        servis = new SobaService(sobaDao, tx);
    }

    static Soba soba(Long id, String broj, int kapacitet, TipSobe tip, StatusSobe status) {
        return new Soba(id, broj, 1, kapacitet, tip, status, null);
    }

    static PopunjenostSobe pop(Soba s, int zauzeto) {
        Spol stanari = zauzeto > 0 ? (s.getTip() == TipSobe.MUSKA ? Spol.M : Spol.Z) : null;
        return new PopunjenostSobe(s, zauzeto, stanari);
    }

    @Nested
    class Kreiranje {

        @Test
        void validnaSobaSeUpisuje() {
            when(sobaDao.findByBroj("40")).thenReturn(Optional.empty());
            when(sobaDao.insert(any())).thenReturn(99L);

            Long id = servis.kreiraj(new Soba(null, " 40 ", 3, 2, TipSobe.ZENSKA, null, "  "));

            assertEquals(99L, id);
            ArgumentCaptor<Soba> c = ArgumentCaptor.forClass(Soba.class);
            verify(sobaDao).insert(c.capture());
            assertEquals("40", c.getValue().getBroj());
            assertEquals(StatusSobe.AKTIVNA, c.getValue().getStatus());
            assertNull(c.getValue().getNapomena());
        }

        @ParameterizedTest
        @ValueSource(ints = {0, -1, 11, 100})
        void nevalidanKapacitetOdbijen(int kapacitet) {
            ValidacijaException e = assertThrows(ValidacijaException.class,
                    () -> servis.kreiraj(soba(null, "40", kapacitet, TipSobe.MUSKA, StatusSobe.AKTIVNA)));
            assertTrue(e.getMessage().contains("Kapacitet"));
            verify(sobaDao, never()).insert(any());
        }

        @ParameterizedTest
        @ValueSource(ints = {1, 10})
        void granicniKapacitetPrihvacen(int kapacitet) {
            when(sobaDao.insert(any())).thenReturn(1L);
            servis.kreiraj(soba(null, "40", kapacitet, TipSobe.MUSKA, StatusSobe.AKTIVNA));
            verify(sobaDao).insert(any());
        }

        @Test
        void prazanBrojOdbijen() {
            assertThrows(ValidacijaException.class,
                    () -> servis.kreiraj(soba(null, "  ", 2, TipSobe.MUSKA, StatusSobe.AKTIVNA)));
        }

        @Test
        void predugBrojOdbijen() {
            assertThrows(ValidacijaException.class,
                    () -> servis.kreiraj(soba(null, "12345678901", 2, TipSobe.MUSKA, StatusSobe.AKTIVNA)));
        }

        @Test
        void sobaBezTipaSeUpisuje() {
            when(sobaDao.findByBroj("40")).thenReturn(Optional.empty());
            when(sobaDao.insert(any())).thenReturn(40L);

            servis.kreiraj(soba(null, "40", 2, null, StatusSobe.AKTIVNA));

            ArgumentCaptor<Soba> c = ArgumentCaptor.forClass(Soba.class);
            verify(sobaDao).insert(c.capture());
            assertNull(c.getValue().getTip());
        }

        @Test
        void spratVanOpsegaOdbijen() {
            Soba s = soba(null, "40", 2, TipSobe.MUSKA, StatusSobe.AKTIVNA);
            s.setSprat(21);
            assertThrows(ValidacijaException.class, () -> servis.kreiraj(s));
        }

        @Test
        void dupliBrojOdbijen() {
            when(sobaDao.findByBroj("19")).thenReturn(Optional.of(soba(5L, "19", 3, TipSobe.MUSKA, StatusSobe.AKTIVNA)));
            ValidacijaException e = assertThrows(ValidacijaException.class,
                    () -> servis.kreiraj(soba(null, "19", 3, TipSobe.MUSKA, StatusSobe.AKTIVNA)));
            assertTrue(e.getMessage().contains("19"));
            verify(sobaDao, never()).insert(any());
        }
    }

    @Nested
    class Izmjena {

        Soba stara = soba(7L, "19", 3, TipSobe.MUSKA, StatusSobe.AKTIVNA);

        void stanara(int n) {
            when(sobaDao.zakljucajZaIzmjenu(7L)).thenReturn(stara);
            when(sobaDao.findPopunjenost(7L)).thenReturn(Optional.of(pop(stara, n)));
        }

        @Test
        void kapacitetIspodBrojaStanaraOdbijen() {
            stanara(2);
            Soba s = stara.kopija();
            s.setKapacitet(1);
            assertThrows(PoslovnoPraviloException.class, () -> servis.izmijeni(s));
            verify(sobaDao, never()).update(any());
        }

        @Test
        void kapacitetJednakBrojuStanaraDozvoljen() {
            stanara(2);
            Soba s = stara.kopija();
            s.setKapacitet(2);
            servis.izmijeni(s);
            verify(sobaDao).update(any());
        }

        @Test
        void promjenaTipaNeUticeNaStanare() {
            stanara(1);
            Soba s = stara.kopija();
            s.setTip(TipSobe.ZENSKA);
            servis.izmijeni(s);
            verify(sobaDao).update(any());
        }

        @Test
        void promjenaTipaPrazneSobeDozvoljena() {
            stanara(0);
            Soba s = stara.kopija();
            s.setTip(TipSobe.ZENSKA);
            servis.izmijeni(s);
            verify(sobaDao).update(any());
        }

        @Test
        void zauzetaSobaNeMozeVanUpotrebe() {
            stanara(1);
            Soba s = stara.kopija();
            s.setStatus(StatusSobe.NEAKTIVNA);
            assertThrows(PoslovnoPraviloException.class, () -> servis.izmijeni(s));
            s.setStatus(StatusSobe.RENOVIRANJE);
            assertThrows(PoslovnoPraviloException.class, () -> servis.izmijeni(s));
        }

        @Test
        void praznaSobaIdeVanUpotrebe() {
            stanara(0);
            Soba s = stara.kopija();
            s.setStatus(StatusSobe.NEAKTIVNA);
            servis.izmijeni(s);
            verify(sobaDao).update(any());
        }

        @Test
        void brojDrugeSobeOdbijen() {
            stanara(0);
            when(sobaDao.findByBroj("20")).thenReturn(Optional.of(soba(8L, "20", 3, TipSobe.ZENSKA, StatusSobe.AKTIVNA)));
            Soba s = stara.kopija();
            s.setBroj("20");
            assertThrows(ValidacijaException.class, () -> servis.izmijeni(s));
        }

        @Test
        void istiBrojIsteSobeDozvoljen() {
            stanara(0);
            when(sobaDao.findByBroj("19")).thenReturn(Optional.of(stara));
            servis.izmijeni(stara.kopija());
            verify(sobaDao).update(any());
        }
    }

    @Nested
    class Brisanje {

        @Test
        void sobaBezHistorijeSeBrise() {
            when(sobaDao.zakljucajZaIzmjenu(3L)).thenReturn(soba(3L, "3", 2, TipSobe.MUSKA, StatusSobe.AKTIVNA));
            when(sobaDao.imaSmjestaj(3L)).thenReturn(false);
            servis.obrisi(3L);
            verify(sobaDao).delete(3L);
        }

        @Test
        void sobaSaHistorijomSeNeBrise() {
            when(sobaDao.zakljucajZaIzmjenu(3L)).thenReturn(soba(3L, "3", 2, TipSobe.MUSKA, StatusSobe.AKTIVNA));
            when(sobaDao.imaSmjestaj(3L)).thenReturn(true);
            PoslovnoPraviloException e = assertThrows(PoslovnoPraviloException.class, () -> servis.obrisi(3L));
            assertTrue(e.getMessage().contains("van upotrebe"));
            verify(sobaDao, never()).delete(any());
        }
    }

    @Nested
    class Popunjenost {

        List<PopunjenostSobe> sobe = List.of(
                pop(soba(1L, "1", 3, TipSobe.MUSKA, StatusSobe.AKTIVNA), 3),
                pop(soba(2L, "4", 3, TipSobe.MUSKA, StatusSobe.AKTIVNA), 2),
                pop(soba(3L, "20", 3, TipSobe.ZENSKA, StatusSobe.AKTIVNA), 1),
                pop(soba(4L, "24", 2, TipSobe.ZENSKA, StatusSobe.AKTIVNA), 0),
                pop(soba(5L, "27", 2, TipSobe.ZENSKA, StatusSobe.NEAKTIVNA), 0));

        @Test
        void sazetakBrojiSamoSobeUUpotrebi() {
            SobeSazetak s = servis.getSazetak(sobe);
            assertEquals(11, s.mjesta());
            assertEquals(6, s.zauzeto());
            assertEquals(3, s.slobodnoMuska());
            assertEquals(4, s.slobodnoZenska());
            assertEquals(5, s.slobodno());
            assertEquals(55, s.popunjenostProcenat());
        }

        @Test
        void praznaListaNemaDijeljenjaNulom() {
            assertEquals(0, servis.getSazetak(List.of()).popunjenostProcenat());
        }

        @Test
        void sobaVanUpotrebeNemaSlobodnihMjesta() {
            assertEquals(0, sobe.get(4).slobodno());
        }

        @Test
        void filterSamoSlobodneITip() {
            when(sobaDao.findPopunjenost()).thenReturn(sobe);
            List<PopunjenostSobe> r = servis.getPopunjenost(new SobaFilter(null, TipSobe.ZENSKA, true));
            assertEquals(List.of("20", "24"), r.stream().map(p -> p.soba().getBroj()).toList());
        }

        /** Bug 13: prazna ženska soba se nudi i muškarcu, soba u kojoj su oba spola nikome. */
        @Test
        void slobodneSobePoSpoluStanaraANePoTipu() {
            Soba praznaZenska = soba(6L, "30", 2, TipSobe.ZENSKA, StatusSobe.AKTIVNA);
            Soba stanaricaUMuskoj = soba(7L, "31", 3, TipSobe.MUSKA, StatusSobe.AKTIVNA);
            Soba mjesovita = soba(8L, "32", 3, TipSobe.MUSKA, StatusSobe.AKTIVNA);
            when(sobaDao.findPopunjenost()).thenReturn(List.of(
                    new PopunjenostSobe(praznaZenska, 0, null),
                    new PopunjenostSobe(stanaricaUMuskoj, 1, Spol.Z),
                    new PopunjenostSobe(mjesovita, 2, null)));

            assertEquals(List.of("30"), servis.getSlobodneSobe(Spol.M).stream()
                    .map(p -> p.soba().getBroj()).toList());
            assertEquals(List.of("30", "31"), servis.getSlobodneSobe(Spol.Z).stream()
                    .map(p -> p.soba().getBroj()).toList());
        }

        @Test
        void slobodneSobeZaZaduzenje() {
            when(sobaDao.findPopunjenost()).thenReturn(sobe);
            List<PopunjenostSobe> r = servis.getSlobodneSobe(Spol.M);
            assertEquals(List.of("4", "24"), r.stream().map(p -> p.soba().getBroj()).toList());
        }

        @Test
        void filterPoSpratu() {
            Soba prizemlje = soba(9L, "2", 3, TipSobe.MUSKA, StatusSobe.AKTIVNA);
            prizemlje.setSprat(0);
            when(sobaDao.findPopunjenost()).thenReturn(List.of(pop(prizemlje, 0), sobe.get(0)));
            assertEquals(1, servis.getPopunjenost(new SobaFilter(0, null, false)).size());
        }
    }
}
