package ba.sczenica.esekretar.model;

/** Ko ulazi u spisak (D-07 §2): samo trenutno smješteni ili svi koji su u AG bili u domu. */
public enum ObuhvatIzvjestaja {
    AKTIVNI("Smješteni (aktivni)"),
    SVI("Svi smješteni u AG");

    private final String naziv;

    ObuhvatIzvjestaja(String naziv) {
        this.naziv = naziv;
    }

    public String getNaziv() {
        return naziv;
    }

    public boolean obuhvata(IzvjestajRed r) {
        return this == AKTIVNI ? r.smjesten() : r.bioSmjesten();
    }

    @Override
    public String toString() {
        return naziv;
    }
}
