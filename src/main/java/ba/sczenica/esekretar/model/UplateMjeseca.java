package ba.sczenica.esekretar.model;

import java.math.BigDecimal;
import java.time.YearMonth;

/**
 * Jedan mjesec AG na grafikonu "Uplate po mjesecima" (D05-09).
 *
 * @param obaveza  zbir cijena svih studenata koji su taj mjesec bili u domu; 0 za mjesec koji nije počeo
 * @param uplaceno zbir uplata evidentiranih za taj mjesec (može postojati i unaprijed)
 * @param poceo    mjesec je počeo do dana obračuna
 */
public record UplateMjeseca(YearMonth mjesec, BigDecimal obaveza, BigDecimal uplaceno, boolean poceo) {

    /** "X", "XI"... */
    public String oznaka() {
        return Mjeseci.rimski(mjesec.getMonthValue());
    }
}
