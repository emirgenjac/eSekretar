package ba.sczenica.esekretar.dao.impl;

import ba.sczenica.esekretar.dao.NotifikacijaDao;
import ba.sczenica.esekretar.model.Notifikacija;
import ba.sczenica.esekretar.util.TransactionManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public class JdbcNotifikacijaDao extends JdbcBaseDao<Notifikacija> implements NotifikacijaDao {

    private static final String KOLONE =
            "id, tip, naslov, poruka, referenca_tip, referenca_id, procitana, kreirano";

    private final JdbcBaseDao<Long> brojac;

    public JdbcNotifikacijaDao(TransactionManager tx) {
        super(tx);
        this.brojac = new JdbcBaseDao<>(tx) {
            @Override
            protected Long mapRow(ResultSet rs) throws SQLException {
                return rs.getLong(1);
            }
        };
    }

    @Override
    protected Notifikacija mapRow(ResultSet rs) throws SQLException {
        Notifikacija n = new Notifikacija();
        n.setId(rs.getLong("id"));
        n.setTip(rs.getString("tip"));
        n.setNaslov(rs.getString("naslov"));
        n.setPoruka(rs.getString("poruka"));
        n.setReferencaTip(rs.getString("referenca_tip"));
        n.setReferencaId(rs.getObject("referenca_id", Long.class));
        n.setProcita(rs.getBoolean("procitana"));
        n.setKreirano(rs.getObject("kreirano", LocalDateTime.class));
        return n;
    }

    @Override
    public List<Notifikacija> lista(int limit) {
        int siguran = Math.max(1, Math.min(limit, 100));
        return query("SELECT " + KOLONE
                + " FROM notifikacija ORDER BY procitana, kreirano DESC LIMIT " + siguran);
    }

    @Override
    public int brojNeprocitanih() {
        return brojac.queryOne("SELECT COUNT(*) FROM notifikacija WHERE procitana = FALSE")
                .orElse(0L).intValue();
    }

    @Override
    public Optional<Notifikacija> aktivnaPoTipu(String tip) {
        return queryOne("SELECT " + KOLONE
                + " FROM notifikacija WHERE tip = ? AND procitana = FALSE ORDER BY kreirano DESC LIMIT 1", tip);
    }

    @Override
    public Long insert(Notifikacija n) {
        Long id = insertAndGetId("""
                INSERT INTO notifikacija (tip, naslov, poruka, referenca_tip, referenca_id, procitana)
                VALUES (?, ?, ?, ?, ?, FALSE)
                """, n.getTip(), n.getNaslov(), n.getPoruka(), n.getReferencaTip(), n.getReferencaId());
        n.setId(id);
        n.setProcita(false);
        return id;
    }

    @Override
    public void izmijeniTekst(Long id, String naslov, String poruka) {
        update("UPDATE notifikacija SET naslov = ?, poruka = ? WHERE id = ?", naslov, poruka, id);
    }

    @Override
    public void oznaciProcitano(Long id) {
        update("UPDATE notifikacija SET procitana = TRUE WHERE id = ?", id);
    }

    @Override
    public void oznaciProcitanePoTipu(String tip) {
        update("UPDATE notifikacija SET procitana = TRUE WHERE tip = ? AND procitana = FALSE", tip);
    }

    @Override
    public void obrisi(Long id) {
        update("DELETE FROM notifikacija WHERE id = ?", id);
    }
}
