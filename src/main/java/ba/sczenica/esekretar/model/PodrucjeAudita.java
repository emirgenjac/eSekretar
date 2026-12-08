package ba.sczenica.esekretar.model;

/** Na šta se promjena u audit logu odnosi (Z-03). Ime konstante ide u {@code audit_log.podrucje}. */
public enum PodrucjeAudita {
    STUDENT("Student"),
    PRIJAVA("Prijava"),
    SMJESTAJ("Smještaj"),
    UPLATA("Uplata"),
    SOBA("Soba"),
    AKADEMSKA_GODINA("Akademska godina"),
    CIJENA("Cijena smještaja"),
    KORISNIK("Korisnik"),
    POSTAVKE("Postavke"),
    BACKUP("Backup"),
    UPIT_SABLON("Šablon upita");

    private final String naziv;

    PodrucjeAudita(String naziv) {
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
