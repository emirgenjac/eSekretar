package ba.sczenica.esekretar.model;

/** Razlog razduženja (kolona smjestaj.razlog_razduzenja). */
public enum RazlogRazduzenja {
    PREMJESTAJ("premješten"),
    ISELJENJE("iseljenje"),
    KRAJ_GODINE("kraj AG"),
    OSTALO("ostalo");

    private final String naziv;

    RazlogRazduzenja(String naziv) {
        this.naziv = naziv;
    }

    public String getNaziv() {
        return naziv;
    }

    @Override
    public String toString() {
        return naziv;
    }
}
