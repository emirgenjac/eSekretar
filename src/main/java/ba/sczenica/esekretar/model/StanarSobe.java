package ba.sczenica.esekretar.model;

import java.time.LocalDate;

/**
 * Red za prikaz stanara sobe (trenutni ili historija), čita se jednim upitom
 * nad smjestaj + prijava + student. Samo za čitanje.
 *
 * @param premjestenUSobu broj sobe u koju je student premješten (samo kad je razlog PREMJESTAJ)
 */
public record StanarSobe(
        Long smjestajId,
        Long prijavaId,
        String ime,
        String prezime,
        String imeRoditelja,
        LocalDate datumZaduzenja,
        LocalDate datumRazduzenja,
        RazlogRazduzenja razlogRazduzenja,
        String premjestenUSobu) {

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

    public String getRazlogPrikaz() {
        if (razlogRazduzenja == null) {
            return "";
        }
        if (razlogRazduzenja == RazlogRazduzenja.PREMJESTAJ && premjestenUSobu != null) {
            return "premješten → " + premjestenUSobu;
        }
        return razlogRazduzenja.getNaziv();
    }
}
