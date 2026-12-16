package ba.sczenica.esekretar.dao.impl;

import ba.sczenica.esekretar.dao.SmjestajDao;
import ba.sczenica.esekretar.model.KandidatZaSmjestaj;
import ba.sczenica.esekretar.model.RazlogRazduzenja;
import ba.sczenica.esekretar.model.Smjestaj;
import ba.sczenica.esekretar.model.Spol;
import ba.sczenica.esekretar.model.StatusPrijave;
import ba.sczenica.esekretar.util.TransactionManager;

import java.sql.Date;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public class JdbcSmjestajDao extends JdbcBaseDao<Smjestaj> implements SmjestajDao {

    private static final String KOLONE = "id, prijava_id, soba_id, datum_zaduzenja, datum_razduzenja, "
            + "razlog_razduzenja, napomena, korisnik_id, kreirano, izmijenjeno";

    private static final String KANDIDATI =
            "SELECT p.id AS prijava_id, st.ime, st.prezime, st.ime_roditelja, st.spol, p.status, "
            + "p.fakultet, p.godina_studija_ciklus, p.broj_kartice "
            + "FROM prijava p JOIN student st ON st.id = p.student_id "
            + "WHERE p.akademska_godina_id = ? AND (? IS NULL OR st.spol = ?) "
            + "AND p.status IN ('PRIJAVLJEN', 'PRIMLJEN') "
            + "AND NOT EXISTS (SELECT 1 FROM smjestaj sm WHERE sm.prijava_id = p.id AND sm.datum_razduzenja IS NULL) "
            + "ORDER BY st.prezime, st.ime, p.id";

    public JdbcSmjestajDao(TransactionManager tx) {
        super(tx);
    }

    @Override
    protected Smjestaj mapRow(ResultSet rs) throws SQLException {
        Smjestaj s = new Smjestaj();
        s.setId(rs.getLong("id"));
        s.setPrijavaId(rs.getLong("prijava_id"));
        s.setSobaId(rs.getLong("soba_id"));
        s.setDatumZaduzenja(datum(rs.getDate("datum_zaduzenja")));
        s.setDatumRazduzenja(datum(rs.getDate("datum_razduzenja")));
        String razlog = rs.getString("razlog_razduzenja");
        s.setRazlogRazduzenja(razlog != null ? RazlogRazduzenja.valueOf(razlog) : null);
        s.setNapomena(rs.getString("napomena"));
        long korisnik = rs.getLong("korisnik_id");
        s.setKorisnikId(rs.wasNull() ? null : korisnik);
        Timestamp k = rs.getTimestamp("kreirano");
        Timestamp i = rs.getTimestamp("izmijenjeno");
        s.setKreirano(k != null ? k.toLocalDateTime() : null);
        s.setIzmijenjeno(i != null ? i.toLocalDateTime() : null);
        return s;
    }

    private static KandidatZaSmjestaj mapKandidat(ResultSet rs) throws SQLException {
        return new KandidatZaSmjestaj(
                rs.getLong("prijava_id"),
                rs.getString("ime"),
                rs.getString("prezime"),
                rs.getString("ime_roditelja"),
                Spol.valueOf(rs.getString("spol")),
                StatusPrijave.valueOf(rs.getString("status")),
                rs.getString("fakultet"),
                rs.getString("godina_studija_ciklus"),
                rs.getString("broj_kartice"));
    }

    private static LocalDate datum(Date d) {
        return d != null ? d.toLocalDate() : null;
    }

    @Override
    public Optional<Smjestaj> findById(Long id) {
        return queryOne("SELECT " + KOLONE + " FROM smjestaj WHERE id = ?", id);
    }

    @Override
    public List<Smjestaj> findAll() {
        return query("SELECT " + KOLONE + " FROM smjestaj ORDER BY datum_zaduzenja, id");
    }

    @Override
    public Long insert(Smjestaj s) {
        return insertAndGetId("INSERT INTO smjestaj (prijava_id, soba_id, datum_zaduzenja, datum_razduzenja, "
                        + "razlog_razduzenja, napomena, korisnik_id) VALUES (?, ?, ?, ?, ?, ?, ?)",
                s.getPrijavaId(), s.getSobaId(), s.getDatumZaduzenja(), s.getDatumRazduzenja(),
                s.getRazlogRazduzenja() != null ? s.getRazlogRazduzenja().name() : null,
                s.getNapomena(), s.getKorisnikId());
    }

    @Override
    public void update(Smjestaj s) {
        update("UPDATE smjestaj SET soba_id = ?, datum_zaduzenja = ?, datum_razduzenja = ?, razlog_razduzenja = ?, "
                        + "napomena = ? WHERE id = ?",
                s.getSobaId(), s.getDatumZaduzenja(), s.getDatumRazduzenja(),
                s.getRazlogRazduzenja() != null ? s.getRazlogRazduzenja().name() : null,
                s.getNapomena(), s.getId());
    }

    @Override
    public void delete(Long id) {
        update("DELETE FROM smjestaj WHERE id = ?", id);
    }

    @Override
    public Optional<Smjestaj> findAktivni(Long prijavaId) {
        return queryOne("SELECT " + KOLONE + " FROM smjestaj WHERE prijava_id = ? AND datum_razduzenja IS NULL",
                prijavaId);
    }

    @Override
    public List<Smjestaj> findByPrijava(Long prijavaId) {
        return query("SELECT " + KOLONE + " FROM smjestaj WHERE prijava_id = ? ORDER BY datum_zaduzenja, id",
                prijavaId);
    }

    @Override
    public int brojAktivnih(Long sobaId) {
        return queryMap("SELECT COUNT(*) FROM smjestaj WHERE soba_id = ? AND datum_razduzenja IS NULL",
                rs -> rs.getInt(1), sobaId).getFirst();
    }

    @Override
    public void razduzi(Long smjestajId, LocalDate datum, RazlogRazduzenja razlog) {
        int n = update("UPDATE smjestaj SET datum_razduzenja = ?, razlog_razduzenja = ? "
                + "WHERE id = ? AND datum_razduzenja IS NULL", datum, razlog.name(), smjestajId);
        if (n != 1) {
            throw new IllegalStateException("Smještaj nije aktivan: " + smjestajId);
        }
    }

    @Override
    public Optional<Spol> findSpolStudenta(Long prijavaId) {
        List<Spol> l = queryMap("SELECT st.spol FROM prijava p JOIN student st ON st.id = p.student_id "
                + "WHERE p.id = ?", rs -> Spol.valueOf(rs.getString(1)), prijavaId);
        return l.isEmpty() ? Optional.empty() : Optional.of(l.getFirst());
    }

    @Override
    public List<Spol> findSpoloviStanara(Long sobaId) {
        return queryMap("""
                SELECT DISTINCT st.spol
                FROM smjestaj sm
                JOIN prijava p ON p.id = sm.prijava_id
                JOIN student st ON st.id = p.student_id
                WHERE sm.soba_id = ? AND sm.datum_razduzenja IS NULL
                """, rs -> Spol.valueOf(rs.getString(1)), sobaId);
    }

    @Override
    public List<KandidatZaSmjestaj> findKandidati(Long godinaId, Spol spol) {
        String oznaka = spol == null ? null : spol.name();
        return queryMap(KANDIDATI, JdbcSmjestajDao::mapKandidat, godinaId, oznaka, oznaka);
    }
}
