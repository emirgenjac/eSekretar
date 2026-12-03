package ba.sczenica.esekretar.util;

import at.favre.lib.crypto.bcrypt.BCrypt;
import java.util.Objects;

/** BCrypt hash lozinke (FR-01, NFR-02). Cost 12, isto kao seed nalog. */
public final class PasswordUtil {

    public static final int COST = 12;

    public String hash(String lozinka) {
        Objects.requireNonNull(lozinka, "lozinka");
        return BCrypt.withDefaults().hashToString(COST, lozinka.toCharArray());
    }

    public boolean provjeri(String lozinka, String hash) {
        if (lozinka == null || hash == null || hash.isBlank()) {
            return false;
        }
        return BCrypt.verifyer().verify(lozinka.toCharArray(), hash.toCharArray()).verified;
    }
}
