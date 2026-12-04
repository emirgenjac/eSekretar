package ba.sczenica.esekretar.report;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

/** Tekstualni prikaz vrijednosti u PDF-u i na ekranu. Prazno ostaje prazno: bez crtice, "null" i nule. */
public final class Formatiranje {

    public static final DateTimeFormatter DATUM = DateTimeFormatter.ofPattern("dd.MM.yyyy.");

    private Formatiranje() {
    }

    public static String tekst(Object vrijednost, TipKolone tip) {
        if (vrijednost == null) {
            return "";
        }
        if (vrijednost instanceof LocalDate d) {
            return d.format(DATUM);
        }
        if (vrijednost instanceof BigDecimal b) {
            return iznos(b);
        }
        if (vrijednost instanceof Double || vrijednost instanceof Float) {
            return iznos(BigDecimal.valueOf(((Number) vrijednost).doubleValue()));
        }
        return vrijednost.toString();
    }

    /** 1234.5 -> "1.234,50" */
    public static String iznos(BigDecimal iznos) {
        DecimalFormatSymbols s = new DecimalFormatSymbols();
        s.setDecimalSeparator(',');
        s.setGroupingSeparator('.');
        DecimalFormat f = new DecimalFormat("#,##0.00", s);
        return f.format(iznos.setScale(2, RoundingMode.HALF_UP));
    }

    public static String datum(LocalDate d) {
        return d == null ? "" : d.format(DATUM);
    }
}
