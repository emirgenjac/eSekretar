package ba.sczenica.esekretar.model;

/**
 * Soba sa brojem aktivnih zaduženja (FR-08).
 * Zauzeto = broj redova u smjestaj gdje je datum_razduzenja IS NULL.
 */
public record PopunjenostSobe(Soba soba, int zauzeto, Spol spolStanara) {

    /** Spol stanara nije poznat (prazna soba ili stariji poziv). */
    public PopunjenostSobe(Soba soba, int zauzeto) {
        this(soba, zauzeto, null);
    }

    /**
     * Prazna soba prima oba spola. Zauzeta prima samo spol onih koji su već unutra
     * (ako su u sobi oba spola, ne prima nikoga).
     */
    public boolean prima(Spol spol) {
        return zauzeto == 0 || spolStanara == spol;
    }

    public boolean uUpotrebi() {
        return soba.getStatus().uUpotrebi();
    }

    /** Slobodna mjesta; soba van upotrebe nema slobodnih mjesta. */
    public int slobodno() {
        return uUpotrebi() ? Math.max(0, soba.getKapacitet() - zauzeto) : 0;
    }

    public boolean imaSlobodnih() {
        return slobodno() > 0;
    }
}
