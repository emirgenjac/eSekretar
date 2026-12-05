package ba.sczenica.esekretar.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Red na ekranu liste čekanja (D05-04, FR-10): prijava na listi, primljena naknadno ili odbijena.
 * Rang ima samo prijava na listi (1 = prva); ostali imaju 0. Rang postavlja ListaCekanjaService.
 *
 * @param soba             broj sobe aktivnog smještaja (samo primljeni naknadno), inače null
 * @param promjenaStatusa  vrijeme posljednje promjene statusa (iz historije)
 */
public record RedListeCekanja(
        Long prijavaId,
        Long studentId,
        String ime,
        String prezime,
        String imeRoditelja,
        Spol spol,
        StatusPrijave status,
        String fakultet,
        String godinaStudijaCiklus,
        BigDecimal bodovi,
        LocalDate datumPrijave,
        String brojKartice,
        boolean primljenNaknadno,
        String razlogOdbijanja,
        String soba,
        LocalDateTime promjenaStatusa,
        int rang) {

    public boolean naListi() {
        return status == StatusPrijave.LISTA_CEKANJA;
    }

    /** "Prezime (ImeRoditelja) Ime", kao u Excelu sekretarice. */
    public String getPunoIme() {
        if (imeRoditelja == null || imeRoditelja.isBlank()) {
            return prezime + " " + ime;
        }
        return prezime + " (" + imeRoditelja + ") " + ime;
    }

    public RedListeCekanja saRangom(int noviRang) {
        return new RedListeCekanja(prijavaId, studentId, ime, prezime, imeRoditelja, spol, status, fakultet,
                godinaStudijaCiklus, bodovi, datumPrijave, brojKartice, primljenNaknadno, razlogOdbijanja, soba,
                promjenaStatusa, noviRang);
    }
}
