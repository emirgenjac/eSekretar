package ba.sczenica.esekretar.model;

/** Tip sobe (kolona soba.tip). */
public enum TipSobe {
    MUSKA("muška", "M"),
    ZENSKA("ženska", "Ž");

    private final String naziv;
    private final String oznaka;

    TipSobe(String naziv, String oznaka) {
        this.naziv = naziv;
        this.oznaka = oznaka;
    }

    public String getNaziv() {
        return naziv;
    }

    /** Kratka oznaka za karticu sobe (M / Ž). */
    public String getOznaka() {
        return oznaka;
    }

    @Override
    public String toString() {
        return naziv;
    }
}
