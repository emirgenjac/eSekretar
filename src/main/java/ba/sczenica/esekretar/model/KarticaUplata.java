package ba.sczenica.esekretar.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Obračun uplata jedne prijave na dan {@code stanjeNa}: red matrice (D06-05), red dugovanja (D06-07)
 * i kartica u unosu uplate (D06-06).
 *
 * @param obaveza  cijena × mjeseci u kojima je student bio u domu, a koji su počeli do {@code stanjeNa}
 * @param uplaceno sve uplate prijave
 * @param dug      obaveza − uplaćeno (može biti negativan ako je plaćeno unaprijed)
 * @param dugDospjeli kao dug, ali samo za završene mjesece (bez tekućeg), kao {@code dug_dospjeli} u pogledu
 */
public record KarticaUplata(
        Long prijavaId,
        String punoIme,
        String soba,
        boolean aktivan,
        LocalDate datumZaduzenja,
        LocalDate datumRazduzenja,
        BigDecimal cijena,
        List<MjesecUplate> mjeseci,
        BigDecimal obaveza,
        BigDecimal uplaceno,
        BigDecimal dug,
        BigDecimal dugDospjeli,
        LocalDate stanjeNa) {

    public boolean isDuznik() {
        return dug.signum() > 0;
    }

    /** Mjeseci koji su počeli, a nisu plaćeni (npr. [10, 11]). */
    public List<Integer> neplaceniMjeseci() {
        return mjeseci.stream().filter(m -> m.stanje() == StanjeMjeseca.NEPLACENO).map(MjesecUplate::broj).toList();
    }

    public MjesecUplate mjesec(int broj) {
        return mjeseci.stream().filter(m -> m.broj() == broj).findFirst().orElse(null);
    }
}
