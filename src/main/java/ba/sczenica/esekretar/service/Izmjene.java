package ba.sczenica.esekretar.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;

/** Sastavlja opis izmjene za historiju promjena (Z-03): samo polja koja su se stvarno promijenila. */
final class Izmjene {

    private static final DateTimeFormatter DATUM = DateTimeFormatter.ofPattern("dd.MM.yyyy.");
    private static final int MAX_VRIJEDNOST = 60;

    private final List<String> stavke = new ArrayList<>();

    /** Upisuje "naziv: staro → novo" ako se vrijednost promijenila. */
    Izmjene polje(String naziv, Object staro, Object novo) {
        if (!jednako(staro, novo)) {
            stavke.add(naziv + ": " + prikaz(staro) + " → " + prikaz(novo));
        }
        return this;
    }

    /** Kao {@link #polje(String, Object, Object)}, ali se vrijednosti za prikaz čitaju tek ako su različite. */
    <T> Izmjene polje(String naziv, T staro, T novo, Function<T, ?> prikaz) {
        if (!jednako(staro, novo)) {
            stavke.add(naziv + ": " + prikaz(staro == null ? null : prikaz.apply(staro)) + " → "
                    + prikaz(novo == null ? null : prikaz.apply(novo)));
        }
        return this;
    }

    /** Za duža polja (napomena): samo da je izmijenjeno, bez vrijednosti. */
    Izmjene tekst(String naziv, String staro, String novo) {
        if (!jednako(staro, novo)) {
            stavke.add(naziv + " izmijenjena");
        }
        return this;
    }

    /** Slobodna stavka, npr. "postavljena nova lozinka". */
    Izmjene dodaj(String stavka) {
        stavke.add(stavka);
        return this;
    }

    boolean prazno() {
        return stavke.isEmpty();
    }

    /** "Izmijenjen student X: telefon: a → b; adresa: c → d" ili "... (bez promjena)". */
    String opis(String pocetak) {
        return prazno() ? pocetak + " (bez promjena podataka)" : pocetak + ": " + String.join("; ", stavke);
    }

    static boolean jednako(Object a, Object b) {
        Object x = normalizuj(a);
        Object y = normalizuj(b);
        if (x instanceof BigDecimal bx && y instanceof BigDecimal by) {
            return bx.compareTo(by) == 0;
        }
        return Objects.equals(x, y);
    }

    static String prikaz(Object v) {
        Object n = normalizuj(v);
        String s;
        if (n == null) {
            s = "(prazno)";
        } else if (n instanceof LocalDate d) {
            s = DATUM.format(d);
        } else if (n instanceof BigDecimal b) {
            s = b.toPlainString().replace('.', ',');
        } else if (n instanceof Boolean b) {
            s = b ? "da" : "ne";
        } else {
            s = n.toString();
        }
        return s.length() <= MAX_VRIJEDNOST ? s : s.substring(0, MAX_VRIJEDNOST - 1) + "…";
    }

    private static Object normalizuj(Object v) {
        if (v instanceof String s && s.isBlank()) {
            return null;
        }
        return v;
    }
}
