package ba.sczenica.esekretar.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ba.sczenica.esekretar.dao.CustomUpitDao;
import ba.sczenica.esekretar.dao.UpitSablonDao;
import ba.sczenica.esekretar.model.AkcijaAudita;
import ba.sczenica.esekretar.model.PodrucjeAudita;
import ba.sczenica.esekretar.model.UpitSablon;
import ba.sczenica.esekretar.query.DefinicijaUpita;
import ba.sczenica.esekretar.query.FilterUpita;
import ba.sczenica.esekretar.query.KolonaUpita;
import ba.sczenica.esekretar.query.OperatorUpita;
import ba.sczenica.esekretar.query.RezultatUpita;
import ba.sczenica.esekretar.query.UpitSql;
import ba.sczenica.esekretar.util.TransactionManager;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/** ESK-25: pokretanje upita, šablon i izvoz. */
@ExtendWith(MockitoExtension.class)
class CustomUpitServiceTest {

    @Mock
    CustomUpitDao upitDao;
    @Mock
    UpitSablonDao sablonDao;
    @Mock
    TransactionManager tx;
    @Mock
    Audit audit;

    CustomUpitService servis;

    @BeforeEach
    void setUp() {
        servis = new CustomUpitService(upitDao, sablonDao, tx, () -> 4L, audit);
        org.mockito.Mockito.lenient().when(tx.inTransaction(any(java.util.function.Supplier.class)))
                .thenAnswer(p -> p.getArgument(0, java.util.function.Supplier.class).get());
    }

    @Test
    void pokreniNeStavljaUnosUSql() {
        String napad = "'; DROP TABLE student; --";
        DefinicijaUpita def = new DefinicijaUpita(List.of(KolonaUpita.PREZIME, KolonaUpita.IME),
                List.of(FilterUpita.jedan(KolonaUpita.PREZIME, OperatorUpita.JEDNAKO, napad)));
        when(upitDao.izvrsi(any(), eq(def.kolone()))).thenReturn(List.of(List.of("A", "B")));

        RezultatUpita rezultat = servis.pokreni(def, 9L);

        ArgumentCaptor<UpitSql> sql = ArgumentCaptor.forClass(UpitSql.class);
        verify(upitDao).izvrsi(sql.capture(), eq(def.kolone()));
        assertFalse(sql.getValue().sql().contains(napad));
        assertEquals(napad, sql.getValue().parametri().get(1));
        assertEquals(1, rezultat.redovi().size());
    }

    @Test
    void sacuvajIUcitajOdbijaTudjuKolonu() {
        when(sablonDao.nadjiPoNazivu("Dug")).thenReturn(Optional.empty());
        when(sablonDao.ubaci(eq("Dug"), any(), eq(4L))).thenReturn(8L);
        when(sablonDao.nadji(8L)).thenReturn(Optional.of(new UpitSablon(8L, "Dug", "{}")));

        DefinicijaUpita def = new DefinicijaUpita(List.of(KolonaUpita.PREZIME, KolonaUpita.DUG),
                List.of(FilterUpita.jedan(KolonaUpita.DUG, OperatorUpita.VECE, "0")));
        servis.sacuvaj("Dug", def);
        verify(audit).zabiljezi(AkcijaAudita.DODAVANJE, PodrucjeAudita.UPIT_SABLON, 8L, "Šablon Dug");

        when(sablonDao.nadji(3L)).thenReturn(Optional.of(new UpitSablon(3L, "Loše",
                "{\"kolone\":[\"LOZINKA\"],\"filteri\":[]}")));
        assertThrows(ValidacijaException.class, () -> servis.ucitaj(3L));
    }

    @Test
    void izvozTraziDvijeKolone() {
        RezultatUpita jedna = new RezultatUpita(List.of(KolonaUpita.IME), List.of(List.of("Ana")));
        assertThrows(ValidacijaException.class, () -> servis.zaIzvoz(jedna, "SC", "Zenica", "2026/2027"));

        RezultatUpita dvije = new RezultatUpita(List.of(KolonaUpita.IME, KolonaUpita.DUG),
                List.of(List.of("Ana", new java.math.BigDecimal("10.00"))));
        assertEquals(2, servis.zaIzvoz(dvije, "SC", "Zenica", "2026/2027").kolone().size());
        assertTrue(servis.zaIzvoz(dvije, "SC", null, "2026/2027").nazivFajla().startsWith("Custom_upit_"));
    }
}
