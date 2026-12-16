package ba.sczenica.esekretar.controller;

import ba.sczenica.esekretar.service.ValidacijaException;
import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeFormatterBuilder;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.time.format.SignStyle;
import java.time.temporal.ChronoField;
import java.util.Map;
import java.util.regex.Pattern;
import javafx.application.Platform;
import javafx.scene.control.DateCell;
import javafx.scene.control.DatePicker;
import javafx.util.StringConverter;

/** Prikaz i unos iznosa (165,00 KM) i datuma (01.10.2026.) na N-01 ekranima. */
final class UnosFormat {

    static final DateTimeFormatter DATUM = DateTimeFormatter.ofPattern("dd.MM.yyyy.");

    /** Ručni unos: dan i mjesec s nulom ili bez nje (1.10.2026.), nepostojeći datum (31.02.) se ne ispravlja. */
    private static final DateTimeFormatter UNOS_DATUMA = new DateTimeFormatterBuilder()
            .appendValue(ChronoField.DAY_OF_MONTH, 1, 2, SignStyle.NOT_NEGATIVE)
            .appendLiteral('.')
            .appendValue(ChronoField.MONTH_OF_YEAR, 1, 2, SignStyle.NOT_NEGATIVE)
            .appendLiteral('.')
            .appendValue(ChronoField.YEAR, 4)
            .appendLiteral('.')
            .toFormatter()
            .withResolverStyle(ResolverStyle.STRICT);

    /** Cijeli broj s tačkama za hiljade i opcionalnim decimalnim zarezom: 165, 1.500, 1.165,50. */
    private static final Pattern DOMACI = Pattern.compile("(\\d+|\\d{1,3}(\\.\\d{3})+)(,\\d{1,2})?");
    /** Decimalna tačka bez hiljada: 165.5, 165.50. */
    private static final Pattern TACKA_DECIMALNA = Pattern.compile("\\d+\\.\\d{1,2}");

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

    /**
     * "165", "165,00", "1.500", "1.165,50" ili "165.5" -> BigDecimal; prazno -> null.
     * Tačka iza koje slijede tačno tri cifre je razdvajanje hiljada, a iza jedne ili dvije cifre
     * decimalni zarez. Sve ostalo (npr. "1e3", "+165", "1,5.0") nije ispravan iznos.
     */
    static BigDecimal parseIznos(String tekst) {
        if (tekst == null || tekst.isBlank()) {
            return null;
        }
        String t = tekst.strip();
        if (t.endsWith("KM")) {
            t = t.substring(0, t.length() - 2);
        }
        t = t.replaceAll("\\s", "");
        String broj;
        if (DOMACI.matcher(t).matches()) {
            broj = t.replace(".", "").replace(',', '.');
        } else if (TACKA_DECIMALNA.matcher(t).matches()) {
            broj = t;
        } else {
            throw new ValidacijaException(Map.of("iznos", "Cijena nije ispravan broj (npr. 165,00)."));
        }
        return new BigDecimal(broj);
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

    /** Kalendar ne nudi dane poslije današnjeg (razduženje, premještaj se ne unose unaprijed). */
    static void bezBuducihDana(DatePicker dp) {
        dp.setDayCellFactory(k -> new DateCell() {
            @Override
            public void updateItem(LocalDate d, boolean prazan) {
                super.updateItem(d, prazan);
                setDisable(prazan || d.isAfter(LocalDate.now()));
            }
        });
    }

    /**
     * Postavlja converter za ručni unos datuma. Tekst koji nije postojeći datum (31.02.2027.) daje
     * praznu vrijednost, ali ostaje upisan u polju (DatePicker ga inače obriše kad polje izgubi fokus),
     * pa forma javi da datum nije ispravan umjesto da ga tiho izbriše ili zamijeni drugim datumom.
     */
    static void postaviDatum(DatePicker dp) {
        DatumConverter c = datumConverter();
        dp.setConverter(c);
        dp.valueProperty().addListener((o, stari, novi) -> {
            String tekst = c.neispravanTekst;
            if (novi != null) {
                c.neispravanTekst = null;
            } else if (tekst != null) {
                // Skin briše polje tek poslije ovog listenera, zato se tekst vraća naknadno.
                Platform.runLater(() -> {
                    if (dp.getValue() == null && dp.getEditor().getText().isEmpty()) {
                        dp.getEditor().setText(tekst);
                    }
                });
            }
        });
    }

    static DatumConverter datumConverter() {
        return new DatumConverter();
    }

    /** Kao {@link #datumIz}, ali upisan tekst koji nije datum baca grešku s datom porukom; prazno polje daje null. */
    static LocalDate datumIliGreska(DatePicker dp, String poruka) {
        LocalDate d = datumIz(dp);
        String tekst = dp.getEditor().getText();
        if (d == null && tekst != null && !tekst.isBlank()) {
            throw new ValidacijaException(poruka);
        }
        return d;
    }

    /** Datum u obliku 01.10.2026.; pamti zadnji tekst koji nije bio ispravan datum. */
    static final class DatumConverter extends StringConverter<LocalDate> {
        private String neispravanTekst;

        @Override
        public String toString(LocalDate d) {
            return datum(d);
        }

        @Override
        public LocalDate fromString(String s) {
            LocalDate d = parseDatum(s);
            neispravanTekst = d == null && s != null && !s.isBlank() ? s : null;
            return d;
        }
    }

    /** "1.10.2026", "01.10.2026." -> datum; prazno, nepostojeći datum (31.02.2027.) ili drugi tekst -> null. */
    static LocalDate parseDatum(String tekst) {
        if (tekst == null || tekst.isBlank()) {
            return null;
        }
        String t = tekst.strip();
        try {
            return LocalDate.parse(t.endsWith(".") ? t : t + ".", UNOS_DATUMA);
        } catch (DateTimeParseException e) {
            return null;
        }
    }
}
