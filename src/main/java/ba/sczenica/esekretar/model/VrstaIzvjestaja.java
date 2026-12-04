package ba.sczenica.esekretar.model;

/** Predefinisani izvještaji (FR-15, mockup D06-09). "Pregled kao Excel" je IZV-13 (E-06). */
public enum VrstaIzvjestaja {
    SMJESTENI("Smješteni studenti", "Smjesteni", true),
    SOBE("Sobe i popunjenost", "Sobe", false),
    LISTA_CEKANJA("Lista čekanja", "Lista_cekanja", false),
    STRANI("Strani studenti", "Strani_studenti", true),
    UPLATE("Uplate i dugovanja", "Uplate", true),
    STATISTIKA("Statistika", "Statistika", false),
    MINISTARSTVO("Ministarstvo", "Ministarstvo", true);

    private final String naziv;
    private final String prefiksFajla;
    private final boolean imaObuhvat;

    VrstaIzvjestaja(String naziv, String prefiksFajla, boolean imaObuhvat) {
        this.naziv = naziv;
        this.prefiksFajla = prefiksFajla;
        this.imaObuhvat = imaObuhvat;
    }

    public String getNaziv() {
        return naziv;
    }

    /** Početak predloženog naziva fajla, bez naših slova (D-07 §9). */
    public String getPrefiksFajla() {
        return prefiksFajla;
    }

    /** Nudi li ekran izbor "Smješteni (aktivni)" / "Svi smješteni u AG". */
    public boolean imaObuhvat() {
        return imaObuhvat;
    }

    /** Sobe ne zavise od AG (zauzetost je trenutna). */
    public boolean zavisiOdGodine() {
        return this != SOBE;
    }

    @Override
    public String toString() {
        return naziv;
    }
}
