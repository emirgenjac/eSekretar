package ba.sczenica.esekretar.dao.impl;

import ba.sczenica.esekretar.dao.ListaCekanjaDao;
import ba.sczenica.esekretar.model.RedListeCekanja;
import ba.sczenica.esekretar.model.Spol;
import ba.sczenica.esekretar.model.StatusPrijave;
import ba.sczenica.esekretar.util.TransactionManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public class JdbcListaCekanjaDao extends JdbcBaseDao<RedListeCekanja> implements ListaCekanjaDao {

    // Aktivan smještaj je najviše jedan po prijavi (uk na smjestaj), pa podupit za sobu vraća jedan red.
    private static final String SELECT =
            "SELECT p.id AS prijava_id, st.id AS student_id, st.ime, st.prezime, st.ime_roditelja, st.spol, "
            + "p.status, p.fakultet, p.godina_studija_ciklus, p.bodovi, p.datum_prijave, p.broj_kartice, "
            + "p.primljen_naknadno, p.razlog_odbijanja, "
            + "(SELECT so.broj FROM smjestaj sm JOIN soba so ON so.id = sm.soba_id "
            + "  WHERE sm.prijava_id = p.id AND sm.datum_razduzenja IS NULL) AS soba, "
            + "(SELECT MAX(h.kreirano) FROM prijava_status_historija h WHERE h.prijava_id = p.id) "
            + "  AS promjena_statusa "
            + "FROM prijava p JOIN student st ON st.id = p.student_id "
            + "WHERE p.akademska_godina_id = ? "
            + "AND (p.status IN ('LISTA_CEKANJA', 'ODBIJEN') OR p.primljen_naknadno) "
            + "ORDER BY st.prezime, st.ime, p.id";

    public JdbcListaCekanjaDao(TransactionManager tx) {
        super(tx);
    }

    @Override
    protected RedListeCekanja mapRow(ResultSet rs) throws SQLException {
        return new RedListeCekanja(
                rs.getLong("prijava_id"),
                rs.getLong("student_id"),
                rs.getString("ime"),
                rs.getString("prezime"),
                rs.getString("ime_roditelja"),
                Spol.valueOf(rs.getString("spol")),
                StatusPrijave.valueOf(rs.getString("status")),
                rs.getString("fakultet"),
                rs.getString("godina_studija_ciklus"),
                rs.getBigDecimal("bodovi"),
                rs.getObject("datum_prijave", LocalDate.class),
                rs.getString("broj_kartice"),
                rs.getBoolean("primljen_naknadno"),
                rs.getString("razlog_odbijanja"),
                rs.getString("soba"),
                rs.getObject("promjena_statusa", LocalDateTime.class),
                0);
    }

    @Override
    public List<RedListeCekanja> findByGodina(Long godinaId) {
        return query(SELECT, godinaId);
    }
}
