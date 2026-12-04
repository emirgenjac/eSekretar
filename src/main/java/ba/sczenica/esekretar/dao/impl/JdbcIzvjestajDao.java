package ba.sczenica.esekretar.dao.impl;

import ba.sczenica.esekretar.dao.IzvjestajDao;
import ba.sczenica.esekretar.model.IzvjestajRed;
import ba.sczenica.esekretar.model.Spol;
import ba.sczenica.esekretar.model.StanjeSmjestaja;
import ba.sczenica.esekretar.model.StatusPrijave;
import ba.sczenica.esekretar.util.TransactionManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;

/** Izvještaji nad pogledom v_student_pregled (D-02); bodovi za listu čekanja dolaze iz prijave. */
public class JdbcIzvjestajDao extends JdbcBaseDao<IzvjestajRed> implements IzvjestajDao {

    static final String SQL = "SELECT v.prijava_id, v.student_id, v.status_prijave, v.stanje_smjestaja, "
            + "v.ime, v.prezime, v.ime_roditelja, v.kanton_sifra, v.kanton, v.opcina, v.adresa, v.spol, v.jmbg, "
            + "v.strani, v.drzava, v.broj_pasosa, v.broj_ugovora, v.fakultet, v.godina_studija_ciklus, "
            + "v.trajanje_studija, v.godina_upisa, v.datum_prijave, v.broj_kartice, p.bodovi, v.soba, v.sprat, "
            + "v.datum_zaduzenja, v.datum_razduzenja "
            + "FROM v_student_pregled v "
            + "JOIN prijava p ON p.id = v.prijava_id "
            + "WHERE v.akademska_godina_id = ? "
            + "ORDER BY v.prezime, v.ime, v.ime_roditelja, v.prijava_id";

    public JdbcIzvjestajDao(TransactionManager tx) {
        super(tx);
    }

    @Override
    public List<IzvjestajRed> findByGodina(Long godinaId) {
        return query(SQL, godinaId);
    }

    @Override
    protected IzvjestajRed mapRow(ResultSet rs) throws SQLException {
        return new IzvjestajRed(
                rs.getLong("prijava_id"),
                rs.getLong("student_id"),
                StatusPrijave.valueOf(rs.getString("status_prijave")),
                StanjeSmjestaja.valueOf(rs.getString("stanje_smjestaja")),
                rs.getString("ime"),
                rs.getString("prezime"),
                rs.getString("ime_roditelja"),
                rs.getString("kanton_sifra"),
                rs.getString("kanton"),
                rs.getString("opcina"),
                rs.getString("adresa"),
                Spol.valueOf(rs.getString("spol")),
                rs.getString("jmbg"),
                rs.getBoolean("strani"),
                rs.getString("drzava"),
                rs.getString("broj_pasosa"),
                rs.getString("broj_ugovora"),
                rs.getString("fakultet"),
                rs.getString("godina_studija_ciklus"),
                rs.getObject("trajanje_studija", Integer.class),
                rs.getObject("godina_upisa", Integer.class),
                rs.getObject("datum_prijave", LocalDate.class),
                rs.getString("broj_kartice"),
                rs.getBigDecimal("bodovi"),
                rs.getString("soba"),
                rs.getObject("sprat", Integer.class),
                rs.getObject("datum_zaduzenja", LocalDate.class),
                rs.getObject("datum_razduzenja", LocalDate.class));
    }
}
