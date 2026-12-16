package ba.sczenica.esekretar.dao.impl;

import ba.sczenica.esekretar.dao.SobaDao;
import ba.sczenica.esekretar.model.PopunjenostSobe;
import ba.sczenica.esekretar.model.RazlogRazduzenja;
import ba.sczenica.esekretar.model.Soba;
import ba.sczenica.esekretar.model.Spol;
import ba.sczenica.esekretar.model.StanarSobe;
import ba.sczenica.esekretar.model.StatusSobe;
import ba.sczenica.esekretar.model.TipSobe;
import ba.sczenica.esekretar.util.TransactionManager;

import java.sql.Date;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public class JdbcSobaDao extends JdbcBaseDao<Soba> implements SobaDao {

    private static final String KOLONE =
            "s.id, s.broj, s.sprat, s.kapacitet, s.tip, s.status, s.napomena, s.kreirano, s.izmijenjeno";

    /** Brojevi su tekst ("19"), ali se sortiraju numerički kad su cijeli brojevi. */
    private static final String REDOSLIJED =
            " ORDER BY s.sprat, CAST(s.broj AS UNSIGNED), s.broj";

    private static final String POPUNJENOST =
            "SELECT " + KOLONE + ", "
            + "(SELECT COUNT(*) FROM smjestaj sm WHERE sm.soba_id = s.id AND sm.datum_razduzenja IS NULL) AS zauzeto, "
            + "(SELECT CASE WHEN COUNT(DISTINCT st.spol) = 1 THEN MIN(st.spol) END "
            + "FROM smjestaj sm JOIN prijava p ON p.id = sm.prijava_id "
            + "JOIN student st ON st.id = p.student_id "
            + "WHERE sm.soba_id = s.id AND sm.datum_razduzenja IS NULL) AS spol_stanara "
            + "FROM soba s";

    private static final String STANARI =
            "SELECT sm.id AS smjestaj_id, sm.prijava_id, st.ime, st.prezime, st.ime_roditelja, "
            + "sm.datum_zaduzenja, sm.datum_razduzenja, sm.razlog_razduzenja, "
            + "(SELECT s2.broj FROM smjestaj sm2 JOIN soba s2 ON s2.id = sm2.soba_id "
            + "  WHERE sm2.prijava_id = sm.prijava_id AND sm2.id <> sm.id "
            + "    AND sm.razlog_razduzenja = 'PREMJESTAJ' AND sm2.datum_zaduzenja >= sm.datum_razduzenja "
            + "  ORDER BY sm2.datum_zaduzenja, sm2.id LIMIT 1) AS premjesten_u "
            + "FROM smjestaj sm "
            + "JOIN prijava p ON p.id = sm.prijava_id "
            + "JOIN student st ON st.id = p.student_id "
            + "WHERE sm.soba_id = ? ";

    public JdbcSobaDao(TransactionManager tx) {
        super(tx);
    }

    @Override
    protected Soba mapRow(ResultSet rs) throws SQLException {
        Soba s = new Soba(
                rs.getLong("id"),
                rs.getString("broj"),
                rs.getInt("sprat"),
                rs.getInt("kapacitet"),
                tipIz(rs.getString("tip")),
                StatusSobe.valueOf(rs.getString("status")),
                rs.getString("napomena"));
        Timestamp k = rs.getTimestamp("kreirano");
        Timestamp i = rs.getTimestamp("izmijenjeno");
        s.setKreirano(k != null ? k.toLocalDateTime() : null);
        s.setIzmijenjeno(i != null ? i.toLocalDateTime() : null);
        return s;
    }

    private PopunjenostSobe mapPopunjenost(ResultSet rs) throws SQLException {
        String spol = rs.getString("spol_stanara");
        return new PopunjenostSobe(mapRow(rs), rs.getInt("zauzeto"),
                spol == null ? null : Spol.valueOf(spol));
    }

    private static StanarSobe mapStanar(ResultSet rs) throws SQLException {
        String razlog = rs.getString("razlog_razduzenja");
        return new StanarSobe(
                rs.getLong("smjestaj_id"),
                rs.getLong("prijava_id"),
                rs.getString("ime"),
                rs.getString("prezime"),
                rs.getString("ime_roditelja"),
                datum(rs.getDate("datum_zaduzenja")),
                datum(rs.getDate("datum_razduzenja")),
                razlog != null ? RazlogRazduzenja.valueOf(razlog) : null,
                rs.getString("premjesten_u"));
    }

    private static LocalDate datum(Date d) {
        return d != null ? d.toLocalDate() : null;
    }

    @Override
    public Optional<Soba> findById(Long id) {
        return queryOne("SELECT " + KOLONE + " FROM soba s WHERE s.id = ?", id);
    }

    @Override
    public List<Soba> findAll() {
        return query("SELECT " + KOLONE + " FROM soba s" + REDOSLIJED);
    }

    @Override
    public List<Soba> findBySprat(int sprat) {
        return query("SELECT " + KOLONE + " FROM soba s WHERE s.sprat = ?" + REDOSLIJED, sprat);
    }

    @Override
    public Optional<Soba> findByBroj(String broj) {
        return queryOne("SELECT " + KOLONE + " FROM soba s WHERE s.broj = ?", broj);
    }

    @Override
    public Long insert(Soba s) {
        return insertAndGetId(
                "INSERT INTO soba (broj, sprat, kapacitet, tip, status, napomena) VALUES (?, ?, ?, ?, ?, ?)",
                s.getBroj(), s.getSprat(), s.getKapacitet(), tip(s), s.getStatus().name(), s.getNapomena());
    }

    @Override
    public void update(Soba s) {
        update("UPDATE soba SET broj = ?, sprat = ?, kapacitet = ?, tip = ?, status = ?, napomena = ? WHERE id = ?",
                s.getBroj(), s.getSprat(), s.getKapacitet(), tip(s), s.getStatus().name(), s.getNapomena(),
                s.getId());
    }

    @Override
    public void delete(Long id) {
        update("DELETE FROM soba WHERE id = ?", id);
    }

    @Override
    public Soba zakljucajZaIzmjenu(Long sobaId) {
        return queryOne("SELECT " + KOLONE + " FROM soba s WHERE s.id = ? FOR UPDATE", sobaId)
                .orElseThrow(() -> new IllegalStateException("Soba ne postoji: " + sobaId));
    }

    @Override
    public List<PopunjenostSobe> findPopunjenost() {
        return queryMap(POPUNJENOST + REDOSLIJED, this::mapPopunjenost);
    }

    @Override
    public Optional<PopunjenostSobe> findPopunjenost(Long sobaId) {
        List<PopunjenostSobe> l = queryMap(POPUNJENOST + " WHERE s.id = ?", this::mapPopunjenost, sobaId);
        return l.isEmpty() ? Optional.empty() : Optional.of(l.get(0));
    }

    @Override
    public boolean imaSmjestaj(Long sobaId) {
        return !queryMap("SELECT 1 FROM smjestaj WHERE soba_id = ? LIMIT 1", rs -> 1, sobaId).isEmpty();
    }

    @Override
    public List<StanarSobe> findStanari(Long sobaId) {
        return queryMap(STANARI + "AND sm.datum_razduzenja IS NULL ORDER BY sm.datum_zaduzenja, sm.id",
                JdbcSobaDao::mapStanar, sobaId);
    }

    @Override
    public List<StanarSobe> findHistorija(Long sobaId) {
        return queryMap(STANARI + "AND sm.datum_razduzenja IS NOT NULL "
                        + "ORDER BY sm.datum_razduzenja DESC, sm.id DESC",
                JdbcSobaDao::mapStanar, sobaId);
    }

    private static TipSobe tipIz(String tip) {
        return tip == null ? null : TipSobe.valueOf(tip);
    }

    private static String tip(Soba s) {
        return s.getTip() == null ? null : s.getTip().name();
    }
}
