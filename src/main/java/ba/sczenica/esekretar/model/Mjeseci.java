package ba.sczenica.esekretar.model;

import java.time.YearMonth;
import java.util.List;
import java.util.stream.Collectors;

/** Oznake mjeseci kao u Excelu sekretarice (X, XI, ... VII). */
public final class Mjeseci {

    private static final String[] RIMSKI = {"I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X", "XI", "XII"};

    private Mjeseci() {
    }

    public static String rimski(int mjesec) {
        if (mjesec < 1 || mjesec > 12) {
            throw new IllegalArgumentException("Mjesec mora biti 1..12: " + mjesec);
        }
        return RIMSKI[mjesec - 1];
    }

    /** npr. "XI 2026" */
    public static String rimski(YearMonth m) {
        return rimski(m.getMonthValue()) + " " + m.getYear();
    }

    /** npr. "X, XI" */
    public static String lista(List<Integer> mjeseci) {
        return mjeseci.stream().map(Mjeseci::rimski).collect(Collectors.joining(", "));
    }
}
