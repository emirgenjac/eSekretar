package ba.sczenica.esekretar.report;

/** Izvoz nije uspio; poruka je za korisnika. */
public class IzvozException extends RuntimeException {

    public static final String FAJL_OTVOREN = "Fajl je otvoren u drugom programu. Zatvorite ga i pokušajte ponovo.";

    public IzvozException(String poruka, Throwable uzrok) {
        super(poruka, uzrok);
    }
}
