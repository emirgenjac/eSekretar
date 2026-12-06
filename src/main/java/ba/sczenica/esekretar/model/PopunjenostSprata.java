package ba.sczenica.esekretar.model;

/**
 * Mjesta i zauzeto na jednom spratu (dashboard D05-09). Broje se samo sobe u upotrebi, kao u
 * sažetku iznad pregleda soba.
 */
public record PopunjenostSprata(int sprat, int mjesta, int zauzeto) {

    public int slobodno() {
        return Math.max(0, mjesta - zauzeto);
    }

    /** "Prizemlje", "1. sprat"... */
    public String naziv() {
        String naziv = Soba.nazivSprata(sprat);
        return Character.toUpperCase(naziv.charAt(0)) + naziv.substring(1);
    }
}
