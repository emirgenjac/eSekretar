package ba.sczenica.esekretar.dao;

import ba.sczenica.esekretar.query.KolonaUpita;
import ba.sczenica.esekretar.query.UpitSql;
import java.util.List;

/** Izvršava samo upit koji je sastavio QueryBuilder. */
public interface CustomUpitDao {

    List<List<Object>> izvrsi(UpitSql upit, List<KolonaUpita> kolone);
}
