package ba.sczenica.esekretar.model;

/** Vrsta promjene u audit logu (Z-03, FR-22). Ime konstante ide u {@code audit_log.akcija}. */
public enum AkcijaAudita {
    DODAVANJE("Dodavanje"),
    IZMJENA("Izmjena"),
    BRISANJE("Brisanje"),
    PROMJENA_STATUSA("Promjena statusa"),
    ZADUZENJE("Zaduženje"),
    PREMJESTAJ("Premještaj"),
    RAZDUZENJE("Razduženje"),
    PRIJAVA_U_SISTEM("Prijava u sistem"),
    NEUSPJELA_PRIJAVA("Neuspjela prijava"),
    ODJAVA("Odjava"),
    PROMJENA_LOZINKE("Promjena lozinke"),
    BACKUP("Backup"),
    RESTORE("Vraćanje backupa");

    private final String naziv;

    AkcijaAudita(String naziv) {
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
