package ba.sczenica.esekretar.model;

import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Jedan backup fajl u folderu backupa.
 * Format imena: {@code esekretar_2026-11-18_0800_auto.sql}.
 * Ako u istoj minuti već postoji fajl, dodaje se redni broj: {@code esekretar_2026-11-18_0800_auto_2.sql}.
 */
public record BackupFajl(Path putanja, LocalDateTime kreiran, VrstaBackupa vrsta, long velicina) {

    public static final String PREFIKS = "esekretar_";
    public static final String EKSTENZIJA = ".sql";

    private static final DateTimeFormatter FORMAT_VREMENA = DateTimeFormatter.ofPattern("yyyy-MM-dd_HHmm");
    private static final Pattern UZORAK = Pattern.compile(
            "^esekretar_(\\d{4}-\\d{2}-\\d{2}_\\d{4})(?:_([a-z-]+))?(?:_(\\d+))?\\.sql$");

    public BackupFajl {
        Objects.requireNonNull(putanja, "putanja");
        Objects.requireNonNull(kreiran, "kreiran");
        Objects.requireNonNull(vrsta, "vrsta");
    }

    public String imeFajla() {
        return putanja.getFileName().toString();
    }

    /** Ime novog fajla; {@code redniBroj} 1 znači bez sufiksa. */
    public static String napraviIme(LocalDateTime vrijeme, VrstaBackupa vrsta, int redniBroj) {
        String osnova = PREFIKS + FORMAT_VREMENA.format(vrijeme) + "_" + vrsta.oznaka();
        return (redniBroj <= 1 ? osnova : osnova + "_" + redniBroj) + EKSTENZIJA;
    }

    /**
     * Čita vrijeme i vrstu iz imena fajla. Fajl bez oznake vrste (stari format iz mockupa)
     * smatra se ručnim. Ostali fajlovi u folderu se ignorišu.
     */
    public static Optional<BackupFajl> izImena(Path putanja, long velicina) {
        Matcher m = UZORAK.matcher(putanja.getFileName().toString());
        if (!m.matches()) {
            return Optional.empty();
        }
        LocalDateTime vrijeme;
        try {
            vrijeme = LocalDateTime.parse(m.group(1), FORMAT_VREMENA);
        } catch (DateTimeParseException e) {
            return Optional.empty();
        }
        VrstaBackupa vrsta = m.group(2) == null ? VrstaBackupa.RUCNI : VrstaBackupa.izOznake(m.group(2));
        if (vrsta == null) {
            return Optional.empty();
        }
        return Optional.of(new BackupFajl(putanja, vrijeme, vrsta, velicina));
    }
}
