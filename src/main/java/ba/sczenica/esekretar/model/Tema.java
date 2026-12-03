package ba.sczenica.esekretar.model;

/** Tema sučelja po korisniku (kolona korisnik.tema, FR-20). */
public enum Tema {
    SVIJETLA,
    TAMNA;

    public static Tema izBaze(String vrijednost) {
        if (vrijednost == null || vrijednost.isBlank()) {
            return SVIJETLA;
        }
        return valueOf(vrijednost);
    }
}
