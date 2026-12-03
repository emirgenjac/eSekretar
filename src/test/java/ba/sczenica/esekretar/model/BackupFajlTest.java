package ba.sczenica.esekretar.model;

import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BackupFajlTest {

    @Test
    void imeIParsiranjeSuUsaglaseni() {
        LocalDateTime t = LocalDateTime.of(2026, 11, 5, 14, 32);
        for (VrstaBackupa v : VrstaBackupa.values()) {
            for (int rb = 1; rb <= 2; rb++) {
                String ime = BackupFajl.napraviIme(t, v, rb);
                BackupFajl b = BackupFajl.izImena(Path.of(ime), 10).orElseThrow();
                assertEquals(t, b.kreiran());
                assertEquals(v, b.vrsta());
            }
        }
        assertEquals("esekretar_2026-11-05_1432_prije-uvoza.sql", BackupFajl.napraviIme(t, VrstaBackupa.PRIJE_UVOZA, 1));
    }

    @Test
    void stariFormatBezVrsteJeRucni() {
        assertEquals(VrstaBackupa.RUCNI,
                BackupFajl.izImena(Path.of("esekretar_2026-11-18_0800.sql"), 1).orElseThrow().vrsta());
    }

    @Test
    void ignoriseNepoznateFajlove() {
        assertTrue(BackupFajl.izImena(Path.of("esekretar_2026-11-18_0800_auto.sql.part"), 1).isEmpty());
        assertTrue(BackupFajl.izImena(Path.of("esekretar_2026-13-45_0800_auto.sql"), 1).isEmpty());
        assertTrue(BackupFajl.izImena(Path.of("esekretar_2026-11-18_0800_nesto.sql"), 1).isEmpty());
        assertTrue(BackupFajl.izImena(Path.of("drugo.sql"), 1).isEmpty());
    }
}
