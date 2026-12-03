package ba.sczenica.esekretar.model;

import static ba.sczenica.esekretar.model.StatusPrijave.ISELJEN;
import static ba.sczenica.esekretar.model.StatusPrijave.LISTA_CEKANJA;
import static ba.sczenica.esekretar.model.StatusPrijave.ODBIJEN;
import static ba.sczenica.esekretar.model.StatusPrijave.PRIJAVLJEN;
import static ba.sczenica.esekretar.model.StatusPrijave.PRIMLJEN;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.EnumSet;
import org.junit.jupiter.api.Test;

/** Prelazi s dijagrama stanja D-03 (docs/dijagrami/stanja-prijave.png). */
class StatusPrijaveTest {

    @Test
    void prelaziKaoNaDijagramu() {
        assertEquals(EnumSet.of(LISTA_CEKANJA, PRIMLJEN, ODBIJEN), PRIJAVLJEN.dozvoljeniPrelazi());
        assertEquals(EnumSet.of(PRIMLJEN, ODBIJEN), LISTA_CEKANJA.dozvoljeniPrelazi());
        assertEquals(EnumSet.of(ISELJEN), PRIMLJEN.dozvoljeniPrelazi());
        assertTrue(ODBIJEN.dozvoljeniPrelazi().isEmpty());
        assertTrue(ISELJEN.dozvoljeniPrelazi().isEmpty());
    }

    @Test
    void odbijenNeMozeUPrimljen() {
        assertFalse(ODBIJEN.mozePreciU(PRIMLJEN));
        assertFalse(PRIMLJEN.mozePreciU(PRIJAVLJEN));
        assertFalse(PRIJAVLJEN.mozePreciU(PRIJAVLJEN));
        assertFalse(PRIJAVLJEN.mozePreciU(null));
        assertTrue(LISTA_CEKANJA.mozePreciU(PRIMLJEN));
    }

    @Test
    void punoImeKaoUExcelu() {
        assertEquals("Genjac (Ime oca) Emir", Student.punoIme("Genjac", "Ime oca", "Emir"));
        assertEquals("Genjac Emir", Student.punoIme("Genjac", " ", "Emir"));
    }
}
