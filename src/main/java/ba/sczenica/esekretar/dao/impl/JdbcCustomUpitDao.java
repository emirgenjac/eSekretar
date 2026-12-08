package ba.sczenica.esekretar.dao.impl;

import ba.sczenica.esekretar.dao.CustomUpitDao;
import ba.sczenica.esekretar.query.KolonaUpita;
import ba.sczenica.esekretar.query.UpitSql;
import ba.sczenica.esekretar.util.TransactionManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public class JdbcCustomUpitDao extends JdbcBaseDao<List<Object>> implements CustomUpitDao {

    public JdbcCustomUpitDao(TransactionManager tx) {
        super(tx);
    }

    @Override
    protected List<Object> mapRow(ResultSet rs) {
        throw new UnsupportedOperationException();
    }

    @Override
    public List<List<Object>> izvrsi(UpitSql upit, List<KolonaUpita> kolone) {
        return queryMap(upit.sql(), rs -> red(rs, kolone), upit.parametri().toArray());
    }

    private static List<Object> red(ResultSet rs, List<KolonaUpita> kolone) throws SQLException {
        List<Object> vrijednosti = new ArrayList<>();
        for (KolonaUpita kolona : kolone) {
            vrijednosti.add(kolona.izBaze(rs));
        }
        return vrijednosti;
    }
}
