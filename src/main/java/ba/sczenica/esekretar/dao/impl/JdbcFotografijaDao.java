package ba.sczenica.esekretar.dao.impl;

import ba.sczenica.esekretar.dao.FotografijaDao;
import ba.sczenica.esekretar.model.Fotografija;
import ba.sczenica.esekretar.util.TransactionManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Optional;

public class JdbcFotografijaDao extends JdbcBaseDao<Fotografija> implements FotografijaDao {

    public JdbcFotografijaDao(TransactionManager tx) {
        super(tx);
    }

    @Override
    protected Fotografija mapRow(ResultSet rs) throws SQLException {
        Fotografija f = new Fotografija();
        f.setStudentId(rs.getLong("student_id"));
        f.setSlika(rs.getBytes("slika"));
        f.setMimeTip(rs.getString("mime_tip"));
        return f;
    }

    @Override
    public Optional<Fotografija> findByStudent(Long studentId) {
        return queryOne("SELECT student_id, slika, mime_tip FROM student_fotografija WHERE student_id = ?",
                studentId);
    }

    @Override
    public void save(Fotografija f) {
        update("INSERT INTO student_fotografija (student_id, slika, mime_tip) VALUES (?, ?, ?) "
                        + "ON DUPLICATE KEY UPDATE slika = VALUES(slika), mime_tip = VALUES(mime_tip)",
                f.getStudentId(), f.getSlika(), f.getMimeTip());
    }

    @Override
    public void delete(Long studentId) {
        update("DELETE FROM student_fotografija WHERE student_id = ?", studentId);
    }
}
