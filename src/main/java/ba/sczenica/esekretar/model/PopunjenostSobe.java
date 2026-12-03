package ba.sczenica.esekretar.model;

/**
 * Soba sa brojem aktivnih zaduženja (FR-08).
 * Zauzeto = broj redova u smjestaj gdje je datum_razduzenja IS NULL.
 */
public record PopunjenostSobe(Soba soba, int zauzeto) {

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
