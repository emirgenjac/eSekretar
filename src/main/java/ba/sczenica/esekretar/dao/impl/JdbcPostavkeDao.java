package ba.sczenica.esekretar.dao.impl;

import ba.sczenica.esekretar.dao.PostavkeDao;
import ba.sczenica.esekretar.util.TransactionManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;

public class JdbcPostavkeDao implements PostavkeDao {

    private final JdbcBaseDao<String> vrijednosti;

    public JdbcPostavkeDao(TransactionManager tx) {
        this.vrijednosti = new JdbcBaseDao<>(tx) {
            @Override
            protected String mapRow(ResultSet rs) throws SQLException {
                return rs.getString(1);
            }
        };
    }

    @Override
    public String vrijednost(String kljuc) {
        List<String> redovi = vrijednosti.query("SELECT vrijednost FROM postavka WHERE kljuc = ?", kljuc);
        if (redovi.isEmpty()) {
            throw new IllegalStateException("Nepoznata postavka: " + kljuc);
        }
        return redovi.getFirst();
    }

    @Override
    public int sacuvaj(String kljuc, String vrijednost) {
        return vrijednosti.update("UPDATE postavka SET vrijednost = ? WHERE kljuc = ?", vrijednost, kljuc);
    }
}
