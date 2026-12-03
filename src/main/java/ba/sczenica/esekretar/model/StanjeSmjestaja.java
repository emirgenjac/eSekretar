package ba.sczenica.esekretar.model;

/**
 * Stanje smještaja prijave, kao kolona stanje_smjestaja u v_student_pregled.
 * Aktivni = zadužen bez razduženja; razduženi = drugi sheet u Excelu (SRS §8.3).
 */
public enum StanjeSmjestaja {
    AKTIVAN("aktivni"),
    RAZDUZEN("razduženi"),
    BEZ_SMJESTAJA("bez smještaja");

    private final String opis;

    StanjeSmjestaja(String opis) {
        this.opis = opis;
    }

    @Override
    public String toString() {
        return opis;
    }
}
