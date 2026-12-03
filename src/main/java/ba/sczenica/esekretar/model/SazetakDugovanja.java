package ba.sczenica.esekretar.model;

import java.math.BigDecimal;
import java.time.YearMonth;

/** Kartice na vrhu ekrana dugovanja (D06-07). */
public record SazetakDugovanja(int brojDuznika, BigDecimal ukupanDug, YearMonth mjesec, BigDecimal naplacenoUMjesecu) {
}
