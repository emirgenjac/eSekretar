package ba.sczenica.esekretar.controller;

import ba.sczenica.esekretar.service.ValidacijaException;
import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Map;
import javafx.scene.control.DatePicker;
import javafx.util.StringConverter;

/** Prikaz i unos iznosa (165,00 KM) i datuma (01.10.2026.) na N-01 ekranima. */
final class UnosFormat {

    static final DateTimeFormatter DATUM = DateTimeFormatter.ofPattern("dd.MM.yyyy.");

    private UnosFormat() {
    }

    static String km(BigDecimal iznos) {
        return iznos == null ? "—" : iznos(iznos) + " KM";
    }

    static String iznos(BigDecimal iznos) {
        DecimalFormatSymbols s = new DecimalFormatSymbols();
        s.setDecimalSeparator(',');
        s.setGroupingSeparator('.');
        return new DecimalFormat("#,##0.00", s).format(iznos);
    }

    static String datum(LocalDate d) {
        return d == null ? "" : DATUM.format(d);
    }

    /** "165", "165,00", "1.165,50" ili "165.5" -> BigDecimal; prazno -> null. */
    static BigDecimal parseIznos(String tekst) {
        if (tekst == null || tekst.isBlank()) {
            return null;
        }
        String t = tekst.replace("KM", "").replace(" ", "").strip();
        if (t.contains(",")) {
            t = t.replace(".", "").replace(',', '.');
        }
        try {
            return new BigDecimal(t);
        } catch (NumberFormatException e) {
            throw new ValidacijaException(Map.of("iznos", "Cijena nije ispravan broj (npr. 165,00)."));
        }
    }

    /**
     * Datum iz DatePicker-a, uključujući ručno upisan tekst koji još nije potvrđen Enterom.
     * Neispravan tekst daje null.
     */
    static LocalDate datumIz(DatePicker dp) {
        String tekst = dp.getEditor().getText();
        if (tekst == null || tekst.isBlank()) {
            // Prije prvog prikaza editor još nije sinhronizovan s vrijednošću.
            return dp.getSkin() == null ? dp.getValue() : null;
        }
        return dp.getConverter().fromString(tekst);
    }

    static StringConverter<LocalDate> datumConverter() {
        return new StringConverter<>() {
            @Override
            public String toString(LocalDate d) {
                return datum(d);
            }

            @Override
            public LocalDate fromString(String s) {
                if (s == null || s.isBlank()) {
                    return null;
                }
                String t = s.strip();
                try {
                    return LocalDate.parse(t.endsWith(".") ? t : t + ".", DATUM);
                } catch (DateTimeParseException e) {
                    return null;
                }
            }
        };
    }
}
