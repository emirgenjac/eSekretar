package ba.sczenica.esekretar.dao.impl;

import ba.sczenica.esekretar.dao.PrijavaStatusHistorijaDao;
import ba.sczenica.esekretar.model.PrijavaStatusHistorija;
import ba.sczenica.esekretar.model.StatusPrijave;
import ba.sczenica.esekretar.util.TransactionManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;

public class JdbcPrijavaStatusHistorijaDao extends JdbcBaseDao<PrijavaStatusHistorija>
        implements PrijavaStatusHistorijaDao {

    public JdbcPrijavaStatusHistorijaDao(TransactionManager tx) {
        super(tx);
    }

    @Override
    protected PrijavaStatusHistorija mapRow(ResultSet rs) throws SQLException {
        PrijavaStatusHistorija h = new PrijavaStatusHistorija();
        h.setId(rs.getLong("id"));
        h.setPrijavaId(rs.getLong("prijava_id"));
        String stari = rs.getString("stari_status");
        h.setStariStatus(stari == null ? null : StatusPrijave.valueOf(stari));
        h.setNoviStatus(StatusPrijave.valueOf(rs.getString("novi_status")));
        h.setNapomena(rs.getString("napomena"));
        h.setKorisnikId(rs.getObject("korisnik_id", Long.class));
        h.setKreirano(rs.getObject("kreirano", LocalDateTime.class));
        return h;
    }

    @Override
    public Long insert(PrijavaStatusHistorija z) {
        Long id = insertAndGetId("INSERT INTO prijava_status_historija (prijava_id, stari_status, novi_status, "
                        + "napomena, korisnik_id) VALUES (?, ?, ?, ?, ?)",
                z.getPrijavaId(), z.getStariStatus() == null ? null : z.getStariStatus().name(),
                z.getNoviStatus().name(), z.getNapomena(), z.getKorisnikId());
        z.setId(id);
        return id;
    }

    @Override
    public List<PrijavaStatusHistorija> findByPrijava(Long prijavaId) {
        return query("SELECT id, prijava_id, stari_status, novi_status, napomena, korisnik_id, kreirano "
                + "FROM prijava_status_historija WHERE prijava_id = ? ORDER BY kreirano, id", prijavaId);
    }
}
