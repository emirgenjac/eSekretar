package ba.sczenica.esekretar.dao.impl;

import ba.sczenica.esekretar.dao.StudentPregledDao;
import ba.sczenica.esekretar.model.Spol;
import ba.sczenica.esekretar.model.StanjeSmjestaja;
import ba.sczenica.esekretar.model.StatusPrijave;
import ba.sczenica.esekretar.model.StudentPregledRed;
import ba.sczenica.esekretar.util.TransactionManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;

/**
 * Lista studenata: student LEFT JOIN v_student_pregled za izabranu AG. Prijava, soba i dug dolaze iz
 * pogleda (isti brojevi kao "Pregled kao Excel"); fotografija samo kao EXISTS, bez čitanja slike.
 */
public class JdbcStudentPregledDao extends JdbcBaseDao<StudentPregledRed> implements StudentPregledDao {

    static final String SQL = "SELECT st.id AS student_id, st.ime, st.prezime, st.ime_roditelja, st.kanton_id, "
            + "k.sifra AS kanton_sifra, st.opcina, st.adresa, st.spol, st.email, st.telefon, st.jmbg, st.broj_licne, "
            + "st.strani, st.broj_pasosa, "
            + "(SELECT GROUP_CONCAT(t.broj ORDER BY t.redoslijed, t.id SEPARATOR ', ') "
            + "   FROM student_telefon_roditelja t WHERE t.student_id = st.id) AS telefoni_roditelja, "
            + "EXISTS (SELECT 1 FROM student_fotografija f WHERE f.student_id = st.id) AS ima_fotografiju, "
            + "v.prijava_id, v.status_prijave, v.stanje_smjestaja, v.broj_ugovora, v.fakultet, "
            + "v.godina_studija_ciklus, v.trajanje_studija, v.godina_upisa, v.datum_prijave, v.broj_kartice, "
            + "v.ljekarsko_uvjerenje, v.fakultetsko_uvjerenje, v.soba, v.datum_zaduzenja, v.dug "
            + "FROM student st "
            + "LEFT JOIN kanton k ON k.id = st.kanton_id "
            + "LEFT JOIN v_student_pregled v ON v.student_id = st.id AND v.akademska_godina_id = ? "
            + "ORDER BY st.prezime, st.ime, st.id";

    public JdbcStudentPregledDao(TransactionManager tx) {
        super(tx);
    }

    @Override
    protected StudentPregledRed mapRow(ResultSet rs) throws SQLException {
        String status = rs.getString("status_prijave");
        String stanje = rs.getString("stanje_smjestaja");
        return new StudentPregledRed(
                rs.getLong("student_id"),
                rs.getObject("prijava_id", Long.class),
                rs.getString("ime"),
                rs.getString("prezime"),
                rs.getString("ime_roditelja"),
                rs.getString("telefoni_roditelja"),
                rs.getObject("kanton_id", Long.class),
                rs.getString("kanton_sifra"),
                rs.getString("opcina"),
                rs.getString("adresa"),
                Spol.valueOf(rs.getString("spol")),
                rs.getString("email"),
                rs.getString("telefon"),
                rs.getString("jmbg"),
                rs.getString("broj_licne"),
                rs.getBoolean("strani"),
                rs.getString("broj_pasosa"),
                rs.getBoolean("ima_fotografiju"),
                status == null ? null : StatusPrijave.valueOf(status),
                stanje == null ? null : StanjeSmjestaja.valueOf(stanje),
                rs.getString("broj_ugovora"),
                rs.getString("fakultet"),
                rs.getString("godina_studija_ciklus"),
                rs.getObject("trajanje_studija", Integer.class),
                rs.getObject("godina_upisa", Integer.class),
                rs.getObject("datum_prijave", LocalDate.class),
                rs.getString("broj_kartice"),
                rs.getBoolean("ljekarsko_uvjerenje"),
                rs.getBoolean("fakultetsko_uvjerenje"),
                rs.getString("soba"),
                rs.getObject("datum_zaduzenja", LocalDate.class),
                rs.getBigDecimal("dug"));
    }

    @Override
    public List<StudentPregledRed> findByGodina(Long godinaId) {
        return query(SQL, godinaId);
    }
}
