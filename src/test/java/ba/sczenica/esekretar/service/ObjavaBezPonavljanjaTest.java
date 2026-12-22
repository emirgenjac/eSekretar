package ba.sczenica.esekretar.service;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** BUGOVI.md 25 i 26: ista poruka se ne objavljuje ponovo, nova se objavi, uklanjanje se ne ponavlja. */
class ObjavaBezPonavljanjaTest {

    private final List<String> pozivi = new ArrayList<>();
    private final ObjavaBezPonavljanja objava = new ObjavaBezPonavljanja(new NotifikacijaObjava() {
        @Override
        public void objavi(String kljuc, String naslov, String poruka) {
            pozivi.add("objavi " + kljuc + ": " + poruka);
        }

        @Override
        public void ukloni(String kljuc) {
            pozivi.add("ukloni " + kljuc);
        }
    });

    @Test
    void istaPorukaSeObjaviSamoJednom() {
        objava.objavi("NEPLACEN_MJESEC", "Neplaćen prethodni mjesec", "XI nije platio 1 student: Alić Selma.");
        objava.objavi("NEPLACEN_MJESEC", "Neplaćen prethodni mjesec", "XI nije platio 1 student: Alić Selma.");
        objava.objavi("NEPLACEN_MJESEC", "Neplaćen prethodni mjesec", "XI nije platio 1 student: Alić Selma.");

        assertEquals(List.of("objavi NEPLACEN_MJESEC: XI nije platio 1 student: Alić Selma."), pozivi);
    }

    @Test
    void novaPorukaSeObjavi() {
        objava.objavi("BACKUP_ZASTARIO", "Backup", "Posljednji backup je star 7 dana.");
        objava.objavi("BACKUP_ZASTARIO", "Backup", "Posljednji backup je star 8 dana.");

        assertEquals(List.of("objavi BACKUP_ZASTARIO: Posljednji backup je star 7 dana.",
                "objavi BACKUP_ZASTARIO: Posljednji backup je star 8 dana."), pozivi);
    }

    @Test
    void poslijeUklanjanjaIstaPorukaSeOpetObjavi() {
        objava.ukloni("BACKUP_ZASTARIO");
        objava.ukloni("BACKUP_ZASTARIO");
        objava.objavi("BACKUP_ZASTARIO", "Backup", "Još nije napravljen nijedan backup baze.");
        objava.ukloni("BACKUP_ZASTARIO");
        objava.objavi("BACKUP_ZASTARIO", "Backup", "Još nije napravljen nijedan backup baze.");

        assertEquals(List.of("ukloni BACKUP_ZASTARIO",
                "objavi BACKUP_ZASTARIO: Još nije napravljen nijedan backup baze.",
                "ukloni BACKUP_ZASTARIO",
                "objavi BACKUP_ZASTARIO: Još nije napravljen nijedan backup baze."), pozivi);
    }

    @Test
    void kljuceviSeNePrate() {
        objava.objavi("A", "Naslov", "isto");
        objava.objavi("B", "Naslov", "isto");

        assertEquals(2, pozivi.size());
    }
}
