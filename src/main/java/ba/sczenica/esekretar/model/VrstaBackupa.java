package ba.sczenica.esekretar.model;

/**
 * Vrsta backupa (FR-19). Upisuje se u ime fajla, a ne u bazu,
 * jer bi restore pregazio podatke o backupima.
 */
public enum VrstaBackupa {

    AUTOMATSKI("auto", "automatski"),
    RUCNI("rucno", "ručno"),
    PRIJE_VRACANJA("prije-vracanja", "prije vraćanja"),
    PRIJE_UVOZA("prije-uvoza", "ručno (prije uvoza)");

    private final String oznaka;
    private final String opis;

    VrstaBackupa(String oznaka, String opis) {
        this.oznaka = oznaka;
        this.opis = opis;
    }

    /** Oznaka u imenu fajla, npr. {@code auto}. */
    public String oznaka() {
        return oznaka;
    }

    /** Tekst za prikaz u tabeli. */
    public String opis() {
        return opis;
    }

    /** Vraća vrstu za oznaku iz imena fajla, ili {@code null} ako oznaka nije poznata. */
    public static VrstaBackupa izOznake(String oznaka) {
        for (VrstaBackupa v : values()) {
            if (v.oznaka.equals(oznaka)) {
                return v;
            }
        }
        return null;
    }
}
