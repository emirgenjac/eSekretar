package ba.sczenica.esekretar.query;

import java.util.List;

/** SQL koji je sastavio {@link QueryBuilder}, sa vrijednostima odvojenim od teksta upita. */
public record UpitSql(String sql, List<Object> parametri) {

    public UpitSql {
        parametri = List.copyOf(parametri);
    }
}
