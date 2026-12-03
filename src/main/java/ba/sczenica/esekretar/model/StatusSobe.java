package ba.sczenica.esekretar.model;

/** Status sobe (kolona soba.status). Samo AKTIVNA soba prima stanare. */
public enum StatusSobe {
    AKTIVNA("aktivna"),
    NEAKTIVNA("van upotrebe"),
    RENOVIRANJE("renoviranje");

    private final String naziv;

    StatusSobe(String naziv) {
        this.naziv = naziv;
    }

    public String getNaziv() {
        return naziv;
    }

    public boolean uUpotrebi() {
        return this == AKTIVNA;
    }

    @Override
    public String toString() {
        return naziv;
    }
}
