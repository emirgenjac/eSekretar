package ba.sczenica.esekretar.model;

import java.math.BigDecimal;
import java.time.YearMonth;

/**
 * Jedan mjesec na kartici uplata prijave.
 *
 * @param obaveza cijena AG ako je student bio u domu bar jedan dan tog mjeseca, inače 0
 * @param uplata  uplata za mjesec ili {@code null}
 */
public record MjesecUplate(YearMonth mjesec, StanjeMjeseca stanje, BigDecimal obaveza, Uplata uplata) {

    public int broj() {
        return mjesec.getMonthValue();
    }

    public BigDecimal uplaceno() {
        return uplata == null ? BigDecimal.ZERO : uplata.getIznos();
    }

    /** Mjesec ulazi u obavezu (student je bio u domu bar jedan dan). */
    public boolean imaObavezu() {
        return obaveza.signum() > 0;
    }
}
