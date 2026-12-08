package ba.sczenica.esekretar.dao.impl;

import ba.sczenica.esekretar.dao.UpitSablonDao;
import ba.sczenica.esekretar.model.UpitSablon;
import ba.sczenica.esekretar.util.TransactionManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

public class JdbcUpitSablonDao extends JdbcBaseDao<UpitSablon> implements UpitSablonDao {

    public JdbcUpitSablonDao(TransactionManager tx) {
        super(tx);
    }

    @Override
    protected UpitSablon mapRow(ResultSet rs) throws SQLException {
        return new UpitSablon(rs.getLong("id"), rs.getString("naziv"), rs.getString("definicija"));
    }

    @Override
    public List<UpitSablon> lista() {
        return query("SELECT id, naziv, definicija FROM upit_sablon ORDER BY naziv");
    }

    @Override
    public Optional<UpitSablon> nadji(long id) {
        return queryOne("SELECT id, naziv, definicija FROM upit_sablon WHERE id = ?", id);
    }

    @Override
    public Optional<UpitSablon> nadjiPoNazivu(String naziv) {
        return queryOne("SELECT id, naziv, definicija FROM upit_sablon WHERE naziv = ?", naziv);
    }

    @Override
    public long ubaci(String naziv, String definicija, Long korisnikId) {
        return insertAndGetId(
                "INSERT INTO upit_sablon (naziv, definicija, korisnik_id) VALUES (?, CAST(? AS JSON), ?)",
                naziv, definicija, korisnikId);
    }

    @Override
    public void azuriraj(long id, String definicija) {
        update("UPDATE upit_sablon SET definicija = CAST(? AS JSON) WHERE id = ?", definicija, id);
    }

    @Override
    public void obrisi(long id) {
        update("DELETE FROM upit_sablon WHERE id = ?", id);
    }
}
