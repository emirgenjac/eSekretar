package ba.sczenica.esekretar.dao.impl;

import ba.sczenica.esekretar.dao.AkademskaGodinaDao;
import ba.sczenica.esekretar.model.AkademskaGodina;
import ba.sczenica.esekretar.util.TransactionManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class JdbcAkademskaGodinaDao extends JdbcBaseDao<AkademskaGodina> implements AkademskaGodinaDao {

    private static final String KOLONE = "id, naziv, datum_od, datum_do, aktivna, kreirano";

    /** Pomoćni upit za brojanje prijava (par id AG, broj). */
    private final JdbcBaseDao<long[]> brojac;

    public JdbcAkademskaGodinaDao(TransactionManager tx) {
        super(tx);
        this.brojac = new JdbcBaseDao<>(tx) {
            @Override
            protected long[] mapRow(ResultSet rs) throws SQLException {
                return new long[] {rs.getLong(1), rs.getLong(2)};
            }
        };
    }

    @Override
    protected AkademskaGodina mapRow(ResultSet rs) throws SQLException {
        AkademskaGodina g = new AkademskaGodina();
        g.setId(rs.getLong("id"));
        g.setNaziv(rs.getString("naziv"));
        g.setDatumOd(rs.getObject("datum_od", LocalDate.class));
        g.setDatumDo(rs.getObject("datum_do", LocalDate.class));
        g.setAktivna(rs.getBoolean("aktivna"));
        g.setKreirano(rs.getObject("kreirano", LocalDateTime.class));
        return g;
    }

    @Override
    public Optional<AkademskaGodina> findById(Long id) {
        return queryOne("SELECT " + KOLONE + " FROM akademska_godina WHERE id = ?", id);
    }

    @Override
    public List<AkademskaGodina> findAll() {
        return query("SELECT " + KOLONE + " FROM akademska_godina ORDER BY datum_od");
    }

    @Override
    public Long insert(AkademskaGodina g) {
        Long id = insertAndGetId(
                "INSERT INTO akademska_godina (naziv, datum_od, datum_do, aktivna) VALUES (?, ?, ?, ?)",
                g.getNaziv(), g.getDatumOd(), g.getDatumDo(), g.isAktivna());
        g.setId(id);
        return id;
    }

    @Override
    public void update(AkademskaGodina g) {
        update("UPDATE akademska_godina SET naziv = ?, datum_od = ?, datum_do = ? WHERE id = ?",
                g.getNaziv(), g.getDatumOd(), g.getDatumDo(), g.getId());
    }

    @Override
    public void delete(Long id) {
        update("DELETE FROM akademska_godina WHERE id = ?", id);
    }

    @Override
    public Optional<AkademskaGodina> findAktivna() {
        return queryOne("SELECT " + KOLONE + " FROM akademska_godina WHERE aktivna = TRUE");
    }

    @Override
    public Optional<AkademskaGodina> findByNaziv(String naziv) {
        return queryOne("SELECT " + KOLONE + " FROM akademska_godina WHERE naziv = ?", naziv);
    }

    @Override
    public void zakljucajSve() {
        query("SELECT " + KOLONE + " FROM akademska_godina FOR UPDATE");
    }

    @Override
    public void postaviAktivnu(Long godinaId) {
        // Redoslijed je bitan: uk_akademska_godina_aktivna ne dozvoljava dvije aktivne ni na trenutak.
        update("UPDATE akademska_godina SET aktivna = FALSE WHERE aktivna = TRUE AND id <> ?", godinaId);
        update("UPDATE akademska_godina SET aktivna = TRUE WHERE id = ?", godinaId);
    }

    @Override
    public Map<Long, Integer> countPrijavePoGodini() {
        Map<Long, Integer> rezultat = new HashMap<>();
        for (long[] red : brojac.query(
                "SELECT akademska_godina_id, COUNT(*) FROM prijava GROUP BY akademska_godina_id")) {
            rezultat.put(red[0], (int) red[1]);
        }
        return rezultat;
    }
}
