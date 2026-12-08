package ba.sczenica.esekretar.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import ba.sczenica.esekretar.model.AkademskaGodina;
import ba.sczenica.esekretar.service.AkademskaGodinaService;
import ba.sczenica.esekretar.service.PoslovnoPraviloException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class IzborAktivneGodineTest {

    private AkademskaGodinaService servis;
    private final List<String> pitanja = new ArrayList<>();
    private final List<String> greske = new ArrayList<>();
    private final AtomicInteger promjene = new AtomicInteger();
    private boolean odgovor;

    @BeforeEach
    void setUp() {
        servis = mock(AkademskaGodinaService.class);
        odgovor = true;
    }

    private IzborAktivneGodine izbor() {
        return new IzborAktivneGodine(servis, p -> {
            pitanja.add(p);
            return odgovor;
        }, greske::add, promjene::incrementAndGet);
    }

    private static AkademskaGodina godina(long id, int godinaOd, boolean aktivna) {
        AkademskaGodina g = new AkademskaGodina(godinaOd + "/" + (godinaOd + 1), LocalDate.of(godinaOd, 10, 1),
                LocalDate.of(godinaOd + 1, 7, 15));
        g.setId(id);
        g.setAktivna(aktivna);
        return g;
    }

    @Test
    void potvrdjenIzborPostavljaAktivnuIOsvjezava() {
        assertTrue(izbor().postavi(godina(2, 2027, false)));

        verify(servis).postaviAktivnu(2L);
        assertEquals(List.of("Postaviti AG 2027/2028 kao aktivnu? Svi ekrani će raditi s ovom godinom."), pitanja);
        assertEquals(1, promjene.get());
        assertTrue(greske.isEmpty());
    }

    @Test
    void odustajanjeNistaNeMijenja() {
        odgovor = false;

        assertFalse(izbor().postavi(godina(2, 2027, false)));

        verify(servis, never()).postaviAktivnu(any());
        assertEquals(0, promjene.get());
    }

    @Test
    void vecAktivnaSeNePitaPonovo() {
        assertFalse(izbor().postavi(godina(1, 2026, true)));
        assertFalse(izbor().postavi(null));

        assertTrue(pitanja.isEmpty());
        verify(servis, never()).postaviAktivnu(any());
    }

    @Test
    void agBezCijenePrikazePorukuIVrati() {
        doThrow(new PoslovnoPraviloException("Prije aktiviranja unesite cijenu smještaja za AG 2027/2028."))
                .when(servis).postaviAktivnu(2L);

        assertFalse(izbor().postavi(godina(2, 2027, false)));

        assertEquals(List.of("Prije aktiviranja unesite cijenu smještaja za AG 2027/2028."), greske);
        assertEquals(0, promjene.get());
    }

    @Test
    void najnovijaAgJePrvaUHeaderu() {
        List<AkademskaGodina> sve = List.of(godina(1, 2025, false), godina(2, 2026, true), godina(3, 2027, false));

        assertEquals(List.of("2027/2028", "2026/2027", "2025/2026"),
                IzborAktivneGodine.poredak(sve).stream().map(AkademskaGodina::getNaziv).toList());
    }
}
