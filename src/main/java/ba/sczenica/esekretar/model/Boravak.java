package ba.sczenica.esekretar.model;

import java.time.LocalDate;

/**
 * Jedan smještaj prijave s podacima studenta, za obračun uplata (N-04). Premješten student ima više
 * boravaka iste prijave. Samo za čitanje.
 *
 * @param datumRazduzenja {@code null} dok je student u sobi
 */
public record Boravak(
        Long prijavaId,
        String prezime,
        String ime,
        String imeRoditelja,
        String soba,
        LocalDate datumZaduzenja,
        LocalDate datumRazduzenja) {

    public boolean isAktivan() {
        return datumRazduzenja == null;
    }

    /** Format kao u Excelu: Prezime (Ime roditelja) Ime. */
    public String getPunoIme() {
        if (imeRoditelja == null || imeRoditelja.isBlank()) {
            return prezime + " " + ime;
        }
        return prezime + " (" + imeRoditelja + ") " + ime;
    }
}
