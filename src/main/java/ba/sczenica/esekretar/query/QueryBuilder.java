package ba.sczenica.esekretar.query;

import ba.sczenica.esekretar.service.ValidacijaException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Gradi parametrizovan SELECT nad {@code v_student_pregled} (FR-16, NFR-02).
 * Imena kolona dolaze samo iz {@link KolonaUpita}. Vrijednosti filtera su parametri.
 * {@code akademska_godina_id} se uvijek doda, korisnik je ne bira.
 */
public final class QueryBuilder {

    static final String POGLED = "v_student_pregled";
    private static final DateTimeFormatter DATUM_UNOS = DateTimeFormatter.ofPattern("d.M.uuuu");

    private QueryBuilder() {
    }

    public static UpitSql sastavi(DefinicijaUpita definicija, long akademskaGodinaId) {
        provjeri(definicija);
        StringBuilder sql = new StringBuilder("SELECT ");
        for (int i = 0; i < definicija.kolone().size(); i++) {
            if (i > 0) {
                sql.append(", ");
            }
            sql.append(definicija.kolone().get(i).sql());
        }
        sql.append(" FROM ").append(POGLED).append(" WHERE akademska_godina_id = ?");
        List<Object> parametri = new ArrayList<>();
        parametri.add(akademskaGodinaId);
        for (FilterUpita filter : definicija.filteri()) {
            dodajFilter(sql, parametri, filter);
        }
        sql.append(" ORDER BY prezime, ime, prijava_id");
        return new UpitSql(sql.toString(), parametri);
    }

    /** Ista pravila kao {@link #sastavi}, bez godine. Koristi se prije snimanja šablona. */
    public static void provjeri(DefinicijaUpita definicija) {
        if (definicija == null || definicija.kolone().isEmpty()) {
            throw new ValidacijaException("Izaberite bar jednu kolonu.");
        }
        Set<KolonaUpita> vidjene = new HashSet<>();
        for (KolonaUpita kolona : definicija.kolone()) {
            if (!vidjene.add(kolona)) {
                throw new ValidacijaException("Kolona je izabrana dva puta: " + kolona.labela());
            }
        }
        for (FilterUpita filter : definicija.filteri()) {
            provjeriFilter(filter);
        }
    }

    private static void provjeriFilter(FilterUpita filter) {
        KolonaUpita kolona = filter.kolona();
        OperatorUpita operator = filter.operator();
        if (kolona == null || operator == null) {
            throw new ValidacijaException("Filter nije potpun.");
        }
        if (!kolona.filter()) {
            throw new ValidacijaException("Kolona se ne može filtrirati: " + kolona.labela());
        }
        if (!operator.dozvoljenZa(kolona.tip())) {
            throw new ValidacijaException("Operator „" + operator.labela() + "“ nije dozvoljen za " + kolona.labela() + ".");
        }
        if (operator.bezVrijednosti()) {
            return;
        }
        if (operator.traziListu()) {
            if (filter.vrijednosti().isEmpty()) {
                throw new ValidacijaException("Unesite bar jednu vrijednost za " + kolona.labela() + ".");
            }
            for (String v : filter.vrijednosti()) {
                parsiraj(kolona, v);
            }
            return;
        }
        parsiraj(kolona, filter.vrijednost());
        if (operator.traziDvijeVrijednosti()) {
            parsiraj(kolona, filter.vrijednostDo());
        }
    }

    private static void dodajFilter(StringBuilder sql, List<Object> parametri, FilterUpita filter) {
        String kolona = filter.kolona().sql();
        OperatorUpita operator = filter.operator();
        if (operator == OperatorUpita.PRAZNO) {
            if (filter.kolona().tip() == TipPolja.TEKST || filter.kolona().tip() == TipPolja.IZBOR) {
                sql.append(" AND (").append(kolona).append(" IS NULL OR ").append(kolona).append(" = '')");
            } else {
                sql.append(" AND ").append(kolona).append(" IS NULL");
            }
            return;
        }
        if (operator == OperatorUpita.SADRZI || operator == OperatorUpita.POCINJE) {
            String tekst = (String) parsiraj(filter.kolona(), filter.vrijednost());
            String like = operator == OperatorUpita.POCINJE ? escapeLike(tekst) + "%" : "%" + escapeLike(tekst) + "%";
            sql.append(" AND ").append(kolona).append(" LIKE ? ESCAPE '!'");
            parametri.add(like);
            return;
        }
        if (operator == OperatorUpita.JEDNO_OD) {
            sql.append(" AND ").append(kolona).append(" IN (");
            for (int i = 0; i < filter.vrijednosti().size(); i++) {
                if (i > 0) {
                    sql.append(", ");
                }
                sql.append('?');
                parametri.add(parsiraj(filter.kolona(), filter.vrijednosti().get(i)));
            }
            sql.append(')');
            return;
        }
        if (operator == OperatorUpita.IZMEDJU) {
            sql.append(" AND ").append(kolona).append(" BETWEEN ? AND ?");
            parametri.add(parsiraj(filter.kolona(), filter.vrijednost()));
            parametri.add(parsiraj(filter.kolona(), filter.vrijednostDo()));
            return;
        }
        String znak = switch (operator) {
            case JEDNAKO -> "=";
            case RAZLICITO -> "<>";
            case MANJE -> "<";
            case MANJE_JEDNAKO -> "<=";
            case VECE -> ">";
            case VECE_JEDNAKO -> ">=";
            default -> throw new ValidacijaException("Operator nije podržan: " + operator.labela());
        };
        sql.append(" AND ").append(kolona).append(' ').append(znak).append(" ?");
        parametri.add(parsiraj(filter.kolona(), filter.vrijednost()));
    }

    static Object parsiraj(KolonaUpita kolona, String raw) {
        if (raw == null || raw.isBlank()) {
            throw new ValidacijaException("Unesite vrijednost za " + kolona.labela() + ".");
        }
        String tekst = raw.strip();
        if (tekst.length() > 200) {
            throw new ValidacijaException("Vrijednost za " + kolona.labela() + " je predugačka.");
        }
        try {
            return switch (kolona.tip()) {
                case TEKST -> tekst;
                case IZBOR -> izbor(kolona, tekst);
                case BROJ -> Integer.valueOf(tekst);
                case NOVAC -> new BigDecimal(tekst.replace(',', '.'));
                case DATUM -> datum(tekst);
                case DA_NE -> daNe(tekst);
            };
        } catch (NumberFormatException e) {
            throw new ValidacijaException("Unesite broj za " + kolona.labela() + ".");
        }
    }

    private static String izbor(KolonaUpita kolona, String tekst) {
        if (!kolona.dozvoljene().isEmpty() && !kolona.dozvoljene().contains(tekst)) {
            throw new ValidacijaException("Nedozvoljena vrijednost za " + kolona.labela() + ".");
        }
        return tekst;
    }

    private static LocalDate datum(String tekst) {
        try {
            return LocalDate.parse(tekst);
        } catch (DateTimeParseException e) {
            try {
                return LocalDate.parse(tekst, DATUM_UNOS);
            } catch (DateTimeParseException e2) {
                throw new ValidacijaException("Datum unesite kao dd.MM.yyyy.");
            }
        }
    }

    private static Boolean daNe(String tekst) {
        String s = tekst.toLowerCase(Locale.ROOT);
        if (s.equals("da") || s.equals("true") || s.equals("1")) {
            return Boolean.TRUE;
        }
        if (s.equals("ne") || s.equals("false") || s.equals("0")) {
            return Boolean.FALSE;
        }
        throw new ValidacijaException("Unesite Da ili Ne.");
    }

    static String escapeLike(String s) {
        return s.replace("!", "!!").replace("%", "!%").replace("_", "!_");
    }
}
