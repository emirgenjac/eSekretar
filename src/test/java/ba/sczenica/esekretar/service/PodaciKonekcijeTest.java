package ba.sczenica.esekretar.service;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PodaciKonekcijeTest {

    @Test
    void citaHostPortIBazuIzJdbcUrl() {
        PodaciKonekcije p = PodaciKonekcije.izJdbcUrl(
                "jdbc:mysql://127.0.0.1:3307/esekretar?useSSL=false&serverTimezone=Europe/Sarajevo", "u", "p");
        assertEquals("127.0.0.1", p.host());
        assertEquals(3307, p.port());
        assertEquals("esekretar", p.baza());
    }

    @Test
    void podrazumijevaniPortJe3306() {
        assertEquals(3306, PodaciKonekcije.izJdbcUrl("jdbc:mysql://localhost/esekretar", "u", "p").port());
    }

    @Test
    void odbijaUrlBezBazeIliDrugiDriver() {
        assertThrows(IllegalArgumentException.class, () -> PodaciKonekcije.izJdbcUrl("jdbc:mysql://localhost:3306/", "u", "p"));
        assertThrows(IllegalArgumentException.class, () -> PodaciKonekcije.izJdbcUrl("jdbc:h2:mem:x", "u", "p"));
    }

    @Test
    void toStringNeOtkrivaLozinku() {
        assertFalse(new PodaciKonekcije("h", 1, "b", "u", "tajna").toString().contains("tajna"));
    }
}
