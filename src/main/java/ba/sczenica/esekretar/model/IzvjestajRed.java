package ba.sczenica.esekretar.model;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Jedna prijava AG iz pogleda {@code v_student_pregled} (+ bodovi iz prijave), za predefinisane izvještaje
 * (FR-15). Samo za čitanje.
 */
public record IzvjestajRed(
        Long prijavaId,
        Long studentId,
        StatusPrijave status,
        StanjeSmjestaja stanje,
        String ime,
        String prezime,
        String imeRoditelja,
        String kantonSifra,
        String kanton,
        String opcina,
        String adresa,
        Spol spol,
        String jmbg,
        boolean strani,
        String drzava,
        String brojPasosa,
        String brojUgovora,
        String fakultet,
        String godinaStudija,
        Integer trajanjeStudija,
        Integer godinaUpisa,
        LocalDate datumPrijave,
        String brojKartice,
        BigDecimal bodovi,
        String soba,
        Integer sprat,
        LocalDate datumZaduzenja,
        LocalDate datumRazduzenja) {

    /** Format kao u Excelu sekretarice: Prezime (Ime roditelja) Ime. */
    public String punoIme() {
        if (imeRoditelja == null || imeRoditelja.isBlank()) {
            return prezime + " " + ime;
        }
        return prezime + " (" + imeRoditelja + ") " + ime;
    }

    public boolean smjesten() {
        return stanje == StanjeSmjestaja.AKTIVAN;
    }

    /** Bio u domu u toj AG bar jedan dan (aktivan ili razdužen). */
    public boolean bioSmjesten() {
        return stanje == StanjeSmjestaja.AKTIVAN || stanje == StanjeSmjestaja.RAZDUZEN;
    }
}
