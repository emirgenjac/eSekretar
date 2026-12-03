package ba.sczenica.esekretar.dao.impl;

import ba.sczenica.esekretar.dao.SifarnikDao;
import ba.sczenica.esekretar.model.Fakultet;
import ba.sczenica.esekretar.model.Kanton;
import ba.sczenica.esekretar.util.TransactionManager;
import java.util.List;

public class JdbcSifarnikDao implements SifarnikDao {

    private final MapperDao<Kanton> kantoni;
    private final MapperDao<Fakultet> fakulteti;

    public JdbcSifarnikDao(TransactionManager tx) {
        this.kantoni = new MapperDao<>(tx, rs -> {
            Kanton k = new Kanton();
            k.setId(rs.getLong("id"));
            k.setSifra(rs.getString("sifra"));
            k.setNaziv(rs.getString("naziv"));
            k.setRedoslijed(rs.getInt("redoslijed"));
            return k;
        });
        this.fakulteti = new MapperDao<>(tx, rs -> {
            Fakultet f = new Fakultet();
            f.setId(rs.getLong("id"));
            f.setNaziv(rs.getString("naziv"));
            f.setAktivan(rs.getBoolean("aktivan"));
            f.setRedoslijed(rs.getInt("redoslijed"));
            return f;
        });
    }

    @Override
    public List<Kanton> findKantoni() {
        return kantoni.query("SELECT id, sifra, naziv, redoslijed FROM kanton ORDER BY redoslijed, naziv");
    }

    @Override
    public List<Fakultet> findFakulteti(boolean samoAktivni) {
        return fakulteti.query("SELECT id, naziv, aktivan, redoslijed FROM fakultet "
                + "WHERE (? = FALSE OR aktivan = TRUE) ORDER BY redoslijed, naziv", samoAktivni);
    }
}
