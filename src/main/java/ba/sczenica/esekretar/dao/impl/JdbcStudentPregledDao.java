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
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Lista studenata: student LEFT JOIN v_student_pregled za izabranu AG. Prijava, soba i dug dolaze iz
 * pogleda (isti brojevi kao "Pregled kao Excel"); fotografija samo kao EXISTS, bez čitanja slike.
 */
public class JdbcStudentPregledDao extends JdbcBaseDao<StudentPregledRed> implements StudentPregledDao {

    private static final String SELECT = "SELECT st.id AS student_id, st.ime, st.prezime, st.ime_roditelja, st.kanton_id, "
            + "k.sifra AS kanton_sifra, st.opcina, st.adresa, st.spol, st.email, st.telefon, st.jmbg, st.broj_licne, "
            + "st.strani, st.broj_pasosa, st.drzava, st.boravak_do, "
            + "(SELECT GROUP_CONCAT(t.broj ORDER BY t.redoslijed, t.id SEPARATOR ', ') "
            + "   FROM student_telefon_roditelja t WHERE t.student_id = st.id) AS telefoni_roditelja, "
            + "EXISTS (SELECT 1 FROM student_fotografija f WHERE f.student_id = st.id) AS ima_fotografiju, "
            + "v.prijava_id, v.status_prijave, v.stanje_smjestaja, v.broj_ugovora, v.fakultet, "
            + "v.godina_studija_ciklus, v.trajanje_studija, v.godina_upisa, v.datum_prijave, v.broj_kartice, "
            + "v.ljekarsko_uvjerenje, v.fakultetsko_uvjerenje, v.soba, v.datum_zaduzenja, v.dug "
            + "FROM student st "
            + "LEFT JOIN kanton k ON k.id = st.kanton_id "
            + "LEFT JOIN v_student_pregled v ON v.student_id = st.id AND v.akademska_godina_id = ? ";

    private static final String REDOSLIJED = "ORDER BY st.prezime, st.ime, st.id";

    static final String SQL = SELECT + REDOSLIJED;

    /**
     * Polja u kojima traži globalna pretraga. COLLATE utf8mb4_0900_ai_ci jer hrvatska kolacija baze
     * č, ć, š, ž tretira kao posebna slova, pa "kovacevic" ne bi našlo "Kovačević".
     */
    private static final String POLJA_PRETRAGE = "CONCAT_WS(' ', st.ime, st.prezime, st.ime_roditelja, st.jmbg, "
            + "st.broj_licne, st.broj_pasosa, st.drzava, st.email, st.telefon, v.broj_ugovora, v.broj_kartice, "
            + "v.soba, v.fakultet) COLLATE utf8mb4_0900_ai_ci LIKE ? ESCAPE '!'";

    static final int MAX_RIJECI = 6;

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
                rs.getString("drzava"),
                rs.getObject("boravak_do", LocalDate.class),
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

    /**
     * Svaka riječ teksta mora postojati u nekom od polja. SQL se slaže samo od konstanti (jedan uslov po
     * riječi), a tekst ide kao parametar s escapanim % i _ (TC-FR14-03, NFR-02).
     */
    @Override
    public List<StudentPregledRed> pretrazi(String tekst, Long godinaId, int limit) {
        List<String> rijeci = rijeci(tekst);
        if (rijeci.isEmpty()) {
            return List.of();
        }
        StringBuilder sql = new StringBuilder(SELECT).append("WHERE ");
        List<Object> params = new ArrayList<>();
        params.add(godinaId);
        for (int i = 0; i < rijeci.size(); i++) {
            sql.append(i == 0 ? "" : " AND ").append(POLJA_PRETRAGE);
            params.add(likeUzorak(rijeci.get(i)));
        }
        sql.append(' ').append(REDOSLIJED).append(" LIMIT ?");
        params.add(limit);
        return query(sql.toString(), params.toArray());
    }

    static List<String> rijeci(String tekst) {
        if (tekst == null || tekst.isBlank()) {
            return List.of();
        }
        return Arrays.stream(tekst.strip().split("\\s+")).limit(MAX_RIJECI).toList();
    }

    /** "50%" -> "%50!%%": znakovi % _ ! se traže doslovno (ESCAPE '!'). */
    static String likeUzorak(String rijec) {
        String doslovno = rijec.replace("!", "!!").replace("%", "!%").replace("_", "!_");
        return "%" + doslovno + "%";
    }
}
