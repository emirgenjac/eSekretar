package ba.sczenica.esekretar.dao.impl;

import ba.sczenica.esekretar.dao.PrenosDao;
import ba.sczenica.esekretar.model.KandidatZaPrenos;
import ba.sczenica.esekretar.model.StatusPrijave;
import ba.sczenica.esekretar.util.TransactionManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;

public class JdbcPrenosDao extends JdbcBaseDao<KandidatZaPrenos> implements PrenosDao {

    // Zadnja soba = soba iz smještaja s najkasnijim zaduženjem (poslije premještaja to je nova soba).
    private static final String SELECT =
            "SELECT p.id AS prijava_id, st.id AS student_id, st.ime, st.prezime, st.ime_roditelja, p.status, "
            + "p.fakultet, p.godina_studija_ciklus, p.trajanje_studija, p.godina_upisa, p.broj_kartice, "
            + "(SELECT so.broj FROM smjestaj sm JOIN soba so ON so.id = sm.soba_id WHERE sm.prijava_id = p.id "
            + "  ORDER BY sm.datum_zaduzenja DESC, sm.id DESC LIMIT 1) AS zadnja_soba, "
            + "EXISTS (SELECT 1 FROM prijava c WHERE c.student_id = p.student_id "
            + "  AND c.akademska_godina_id = ?) AS u_cilju "
            + "FROM prijava p JOIN student st ON st.id = p.student_id "
            + "WHERE p.akademska_godina_id = ? "
            + "ORDER BY st.prezime, st.ime, p.id";

    public JdbcPrenosDao(TransactionManager tx) {
        super(tx);
    }

    @Override
    protected KandidatZaPrenos mapRow(ResultSet rs) throws SQLException {
        return new KandidatZaPrenos(
                rs.getLong("prijava_id"),
                rs.getLong("student_id"),
                rs.getString("ime"),
                rs.getString("prezime"),
                rs.getString("ime_roditelja"),
                StatusPrijave.valueOf(rs.getString("status")),
                rs.getString("fakultet"),
                rs.getString("godina_studija_ciklus"),
                rs.getObject("trajanje_studija", Integer.class),
                rs.getObject("godina_upisa", Integer.class),
                rs.getString("broj_kartice"),
                rs.getString("zadnja_soba"),
                rs.getBoolean("u_cilju"),
                null);
    }

    @Override
    public List<KandidatZaPrenos> findKandidati(Long izGodinaId, Long uGodinaId) {
        return query(SELECT, uGodinaId, izGodinaId);
    }
}
