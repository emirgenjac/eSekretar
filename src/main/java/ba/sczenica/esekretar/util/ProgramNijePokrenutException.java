package ba.sczenica.esekretar.util;

import java.io.IOException;

/** Program nije ni pokrenut: ne postoji na zadanoj putanji ili se ne može izvršiti. */
public class ProgramNijePokrenutException extends IOException {

    public ProgramNijePokrenutException(String program, Throwable uzrok) {
        super("Ne mogu pokrenuti " + program, uzrok);
    }
}
