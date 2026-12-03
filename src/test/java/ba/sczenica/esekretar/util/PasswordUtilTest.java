package ba.sczenica.esekretar.util;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class PasswordUtilTest {

    private final PasswordUtil lozinke = new PasswordUtil();

    @Test
    void hashNijeOtvoreniTekstIProvjeraRadi() {
        String hash = lozinke.hash("admin");

        assertNotEquals("admin", hash);
        assertTrue(hash.startsWith("$2a$" + PasswordUtil.COST + "$"));
        assertTrue(lozinke.provjeri("admin", hash));
        assertFalse(lozinke.provjeri("pogresno", hash));
        assertFalse(lozinke.provjeri(null, hash));
        assertFalse(lozinke.provjeri("admin", null));
        assertFalse(lozinke.provjeri("admin", " "));
    }
}
