package ba.sczenica.esekretar.dao.impl;

import ba.sczenica.esekretar.dao.CijenaSmjestajaDao;
import ba.sczenica.esekretar.model.CijenaSmjestaja;
import ba.sczenica.esekretar.util.TransactionManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public class JdbcCijenaSmjestajaDao extends JdbcBaseDao<CijenaSmjestaja> implements CijenaSmjestajaDao {

    private static final String SELECT = """
            SELECT c.id, c.akademska_godina_id, c.iznos, c.broj_odluke, c.datum_odluke, c.napomena, c.korisnik_id,
                   c.kreirano, c.izmijenjeno, ag.naziv AS naziv_godine
            FROM cijena_smjestaja c
            JOIN akademska_godina ag ON ag.id = c.akademska_godina_id
            """;

    public JdbcCijenaSmjestajaDao(TransactionManager tx) {
        super(tx);
    }

    @Override
    protected CijenaSmjestaja mapRow(ResultSet rs) throws SQLException {
        CijenaSmjestaja c = new CijenaSmjestaja();
        c.setId(rs.getLong("id"));
        c.setAkademskaGodinaId(rs.getLong("akademska_godina_id"));
        c.setIznos(rs.getBigDecimal("iznos"));
        c.setBrojOdluke(rs.getString("broj_odluke"));
        c.setDatumOdluke(rs.getObject("datum_odluke", LocalDate.class));
        c.setNapomena(rs.getString("napomena"));
        c.setKorisnikId(rs.getObject("korisnik_id", Long.class));
        c.setKreirano(rs.getObject("kreirano", LocalDateTime.class));
        c.setIzmijenjeno(rs.getObject("izmijenjeno", LocalDateTime.class));
        c.setNazivGodine(rs.getString("naziv_godine"));
        return c;
    }

    @Override
    public Optional<CijenaSmjestaja> findByGodina(Long godinaId) {
        return queryOne(SELECT + " WHERE c.akademska_godina_id = ?", godinaId);
    }

    @Override
    public void save(CijenaSmjestaja c) {
        if (c.getId() == null) {
            c.setId(insertAndGetId("""
                    INSERT INTO cijena_smjestaja (akademska_godina_id, iznos, broj_odluke, datum_odluke, napomena, korisnik_id)
                    VALUES (?, ?, ?, ?, ?, ?)""",
                    c.getAkademskaGodinaId(), c.getIznos(), c.getBrojOdluke(), c.getDatumOdluke(), c.getNapomena(), c.getKorisnikId()));
        } else {
            update("""
                    UPDATE cijena_smjestaja SET iznos = ?, broj_odluke = ?, datum_odluke = ?, napomena = ?, korisnik_id = ?
                    WHERE id = ?""",
                    c.getIznos(), c.getBrojOdluke(), c.getDatumOdluke(), c.getNapomena(), c.getKorisnikId(), c.getId());
        }
    }

    @Override
    public List<CijenaSmjestaja> findHistorija() {
        return query(SELECT + " ORDER BY ag.datum_od DESC");
    }

    @Override
    public void deleteByGodina(Long godinaId) {
        update("DELETE FROM cijena_smjestaja WHERE akademska_godina_id = ?", godinaId);
    }
}
