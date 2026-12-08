package ba.sczenica.esekretar.query;

import java.util.List;

/**
 * Jedan filter custom upita. Vrijednosti su još tekst iz forme ili šablona;
 * {@link QueryBuilder} ih parsira i šalje kao parametre, ne kao dio SQL-a.
 */
public record FilterUpita(
        KolonaUpita kolona,
        OperatorUpita operator,
        String vrijednost,
        String vrijednostDo,
        List<String> vrijednosti) {

    public FilterUpita {
        vrijednosti = vrijednosti == null ? List.of() : List.copyOf(vrijednosti);
    }

    public static FilterUpita jedan(KolonaUpita kolona, OperatorUpita operator, String vrijednost) {
        return new FilterUpita(kolona, operator, vrijednost, null, List.of());
    }

    public static FilterUpita prazno(KolonaUpita kolona) {
        return new FilterUpita(kolona, OperatorUpita.PRAZNO, null, null, List.of());
    }

    public static FilterUpita izmedju(KolonaUpita kolona, String od, String doVrijednosti) {
        return new FilterUpita(kolona, OperatorUpita.IZMEDJU, od, doVrijednosti, List.of());
    }

    public static FilterUpita jednoOd(KolonaUpita kolona, List<String> vrijednosti) {
        return new FilterUpita(kolona, OperatorUpita.JEDNO_OD, null, null, vrijednosti);
    }
}
