package ba.sczenica.esekretar.dao.impl;

import ba.sczenica.esekretar.dao.UplataDao;
import ba.sczenica.esekretar.model.Boravak;
import ba.sczenica.esekretar.model.Uplata;
import ba.sczenica.esekretar.util.TransactionManager;

import java.math.BigDecimal;
import java.sql.Date;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public class JdbcUplataDao extends JdbcBaseDao<Uplata> implements UplataDao {

    private static final String KOLONE = "u.id, u.prijava_id, u.mjesec, u.iznos, u.datum_uplate, u.broj_priznanice, "
            + "u.napomena, u.korisnik_id, u.kreirano, u.izmijenjeno";

    private static final String BORAVCI =
            "SELECT s.prijava_id, st.prezime, st.ime, st.ime_roditelja, so.broj AS soba, "
            + "s.datum_zaduzenja, s.datum_razduzenja "
            + "FROM smjestaj s "
            + "JOIN prijava p ON p.id = s.prijava_id "
            + "JOIN student st ON st.id = p.student_id "
            + "JOIN soba so ON so.id = s.soba_id ";

    private static final String BORAVCI_RED = " ORDER BY st.prezime, st.ime, s.prijava_id, s.datum_zaduzenja, s.id";

    public JdbcUplataDao(TransactionManager tx) {
        super(tx);
    }

    @Override
    protected Uplata mapRow(ResultSet rs) throws SQLException {
        Uplata u = new Uplata();
        u.setId(rs.getLong("id"));
        u.setPrijavaId(rs.getLong("prijava_id"));
        u.setMjesec(rs.getInt("mjesec"));
        u.setIznos(rs.getBigDecimal("iznos"));
        u.setDatumUplate(datum(rs.getDate("datum_uplate")));
        u.setBrojPriznanice(rs.getString("broj_priznanice"));
        u.setNapomena(rs.getString("napomena"));
        long korisnik = rs.getLong("korisnik_id");
        u.setKorisnikId(rs.wasNull() ? null : korisnik);
        Timestamp k = rs.getTimestamp("kreirano");
        Timestamp i = rs.getTimestamp("izmijenjeno");
        u.setKreirano(k != null ? k.toLocalDateTime() : null);
        u.setIzmijenjeno(i != null ? i.toLocalDateTime() : null);
        return u;
    }

    private static Boravak mapBoravak(ResultSet rs) throws SQLException {
        return new Boravak(
                rs.getLong("prijava_id"),
                rs.getString("prezime"),
                rs.getString("ime"),
                rs.getString("ime_roditelja"),
                rs.getString("soba"),
                datum(rs.getDate("datum_zaduzenja")),
                datum(rs.getDate("datum_razduzenja")));
    }

    private static LocalDate datum(Date d) {
        return d != null ? d.toLocalDate() : null;
    }

    @Override
    public Optional<Uplata> findById(Long id) {
        return queryOne("SELECT " + KOLONE + " FROM uplata u WHERE u.id = ?", id);
    }

    @Override
    public List<Uplata> findAll() {
        return query("SELECT " + KOLONE + " FROM uplata u ORDER BY u.prijava_id, u.id");
    }

    @Override
    public Long insert(Uplata u) {
        Long id = insertAndGetId("INSERT INTO uplata (prijava_id, mjesec, iznos, datum_uplate, broj_priznanice, "
                        + "napomena, korisnik_id) VALUES (?, ?, ?, ?, ?, ?, ?)",
                u.getPrijavaId(), u.getMjesec(), u.getIznos(), u.getDatumUplate(), u.getBrojPriznanice(),
                u.getNapomena(), u.getKorisnikId());
        u.setId(id);
        return id;
    }

    @Override
    public void update(Uplata u) {
        update("UPDATE uplata SET iznos = ?, datum_uplate = ?, broj_priznanice = ?, napomena = ?, korisnik_id = ? "
                        + "WHERE id = ?",
                u.getIznos(), u.getDatumUplate(), u.getBrojPriznanice(), u.getNapomena(), u.getKorisnikId(),
                u.getId());
    }

    @Override
    public void delete(Long id) {
        update("DELETE FROM uplata WHERE id = ?", id);
    }

    @Override
    public List<Uplata> findByPrijava(Long prijavaId) {
        return query("SELECT " + KOLONE + " FROM uplata u WHERE u.prijava_id = ? ORDER BY u.id", prijavaId);
    }

    @Override
    public Optional<Uplata> findByPrijavaAndMjesec(Long prijavaId, int mjesec) {
        return queryOne("SELECT " + KOLONE + " FROM uplata u WHERE u.prijava_id = ? AND u.mjesec = ?",
                prijavaId, mjesec);
    }

    @Override
    public List<Uplata> findByGodina(Long godinaId) {
        return query("SELECT " + KOLONE + " FROM uplata u JOIN prijava p ON p.id = u.prijava_id "
                + "WHERE p.akademska_godina_id = ? ORDER BY u.prijava_id, u.id", godinaId);
    }

    @Override
    public List<Boravak> findBoravci(Long godinaId) {
        return queryMap(BORAVCI + "WHERE p.akademska_godina_id = ?" + BORAVCI_RED, JdbcUplataDao::mapBoravak,
                godinaId);
    }

    @Override
    public List<Boravak> findBoravciPrijave(Long prijavaId) {
        return queryMap(BORAVCI + "WHERE s.prijava_id = ?" + BORAVCI_RED, JdbcUplataDao::mapBoravak, prijavaId);
    }

    @Override
    public BigDecimal zbirUplacenog(Long godinaId, LocalDate od, LocalDate doDatuma) {
        return queryMap("SELECT COALESCE(SUM(u.iznos), 0) FROM uplata u JOIN prijava p ON p.id = u.prijava_id "
                        + "WHERE p.akademska_godina_id = ? AND u.datum_uplate BETWEEN ? AND ?",
                rs -> rs.getBigDecimal(1), godinaId, od, doDatuma).getFirst();
    }
}
