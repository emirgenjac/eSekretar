package ba.sczenica.esekretar.dao.impl;

import ba.sczenica.esekretar.dao.StudentDao;
import ba.sczenica.esekretar.model.Spol;
import ba.sczenica.esekretar.model.Student;
import ba.sczenica.esekretar.model.TelefonRoditelja;
import ba.sczenica.esekretar.util.TransactionManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

public class JdbcStudentDao extends JdbcBaseDao<Student> implements StudentDao {

    private static final String KOLONE = "id, ime, prezime, ime_roditelja, jmbg, broj_licne, spol, adresa, opcina, "
            + "kanton_id, telefon, email, strani, drzava, broj_pasosa, program_razmjene, boravak_od, boravak_do, "
            + "napomena, kreirano, izmijenjeno";

    private final MapperDao<TelefonRoditelja> telefoni;
    private final MapperDao<String> tekst;
    private final MapperDao<Long> broj;

    public JdbcStudentDao(TransactionManager tx) {
        super(tx);
        this.telefoni = new MapperDao<>(tx, rs -> {
            TelefonRoditelja t = new TelefonRoditelja();
            t.setId(rs.getLong("id"));
            t.setStudentId(rs.getLong("student_id"));
            t.setBroj(rs.getString("broj"));
            t.setOpis(rs.getString("opis"));
            t.setRedoslijed(rs.getInt("redoslijed"));
            return t;
        });
        this.tekst = new MapperDao<>(tx, rs -> rs.getString(1));
        this.broj = new MapperDao<>(tx, rs -> rs.getLong(1));
    }

    @Override
    protected Student mapRow(ResultSet rs) throws SQLException {
        Student s = new Student();
        s.setId(rs.getLong("id"));
        s.setIme(rs.getString("ime"));
        s.setPrezime(rs.getString("prezime"));
        s.setImeRoditelja(rs.getString("ime_roditelja"));
        s.setJmbg(rs.getString("jmbg"));
        s.setBrojLicne(rs.getString("broj_licne"));
        s.setSpol(Spol.valueOf(rs.getString("spol")));
        s.setAdresa(rs.getString("adresa"));
        s.setOpcina(rs.getString("opcina"));
        s.setKantonId(rs.getObject("kanton_id", Long.class));
        s.setTelefon(rs.getString("telefon"));
        s.setEmail(rs.getString("email"));
        s.setStrani(rs.getBoolean("strani"));
        s.setDrzava(rs.getString("drzava"));
        s.setBrojPasosa(rs.getString("broj_pasosa"));
        s.setProgramRazmjene(rs.getString("program_razmjene"));
        s.setBoravakOd(rs.getObject("boravak_od", LocalDate.class));
        s.setBoravakDo(rs.getObject("boravak_do", LocalDate.class));
        s.setNapomena(rs.getString("napomena"));
        s.setKreirano(rs.getObject("kreirano", LocalDateTime.class));
        s.setIzmijenjeno(rs.getObject("izmijenjeno", LocalDateTime.class));
        return s;
    }

    @Override
    public Optional<Student> findById(Long id) {
        Optional<Student> s = queryOne("SELECT " + KOLONE + " FROM student WHERE id = ?", id);
        s.ifPresent(st -> st.setTelefoniRoditelja(findTelefoneRoditelja(st.getId())));
        return s;
    }

    @Override
    public List<Student> findAll() {
        return query("SELECT " + KOLONE + " FROM student ORDER BY prezime, ime, id");
    }

    @Override
    public Long insert(Student s) {
        Long id = insertAndGetId("INSERT INTO student (ime, prezime, ime_roditelja, jmbg, broj_licne, spol, adresa, "
                        + "opcina, kanton_id, telefon, email, strani, drzava, broj_pasosa, program_razmjene, "
                        + "boravak_od, boravak_do, napomena) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                parametri(s));
        s.setId(id);
        return id;
    }

    @Override
    public void update(Student s) {
        Object[] p = parametri(s);
        Object[] sId = Arrays.copyOf(p, p.length + 1);
        sId[p.length] = s.getId();
        update("UPDATE student SET ime = ?, prezime = ?, ime_roditelja = ?, jmbg = ?, broj_licne = ?, spol = ?, "
                + "adresa = ?, opcina = ?, kanton_id = ?, telefon = ?, email = ?, strani = ?, drzava = ?, "
                + "broj_pasosa = ?, program_razmjene = ?, boravak_od = ?, boravak_do = ?, napomena = ? "
                + "WHERE id = ?", sId);
    }

    private static Object[] parametri(Student s) {
        return new Object[] {s.getIme(), s.getPrezime(), s.getImeRoditelja(), s.getJmbg(), s.getBrojLicne(),
                s.getSpol().name(), s.getAdresa(), s.getOpcina(), s.getKantonId(), s.getTelefon(), s.getEmail(),
                s.isStrani(), s.getDrzava(), s.getBrojPasosa(), s.getProgramRazmjene(), s.getBoravakOd(),
                s.getBoravakDo(), s.getNapomena()};
    }

    /** Prijave, historija statusa, telefoni i fotografija se brišu kaskadno (V1__init.sql). */
    @Override
    public void delete(Long id) {
        update("DELETE FROM student WHERE id = ?", id);
    }

    @Override
    public Optional<Student> findByJmbg(String jmbg) {
        return queryOne("SELECT " + KOLONE + " FROM student WHERE jmbg = ?", jmbg);
    }

    @Override
    public Optional<Student> findByBrojPasosa(String brojPasosa) {
        return queryOne("SELECT " + KOLONE + " FROM student WHERE broj_pasosa = ?", brojPasosa);
    }

    @Override
    public void snimiTelefoneRoditelja(Long studentId, List<TelefonRoditelja> lista) {
        telefoni.update("DELETE FROM student_telefon_roditelja WHERE student_id = ?", studentId);
        int redoslijed = 0;
        for (TelefonRoditelja t : lista) {
            t.setStudentId(studentId);
            t.setRedoslijed(redoslijed++);
            t.setId(telefoni.insertAndGetId(
                    "INSERT INTO student_telefon_roditelja (student_id, broj, opis, redoslijed) VALUES (?, ?, ?, ?)",
                    studentId, t.getBroj(), t.getOpis(), t.getRedoslijed()));
        }
    }

    @Override
    public List<TelefonRoditelja> findTelefoneRoditelja(Long studentId) {
        return telefoni.query("SELECT id, student_id, broj, opis, redoslijed FROM student_telefon_roditelja "
                + "WHERE student_id = ? ORDER BY redoslijed, id", studentId);
    }

    @Override
    public List<String> findOpcine() {
        return tekst.query("SELECT DISTINCT opcina FROM student WHERE opcina IS NOT NULL AND opcina <> '' "
                + "ORDER BY opcina");
    }

    @Override
    public boolean imaSmjestajIliUplate(Long studentId) {
        return broj.query("SELECT (EXISTS (SELECT 1 FROM smjestaj s JOIN prijava p ON p.id = s.prijava_id "
                        + "WHERE p.student_id = ?) OR EXISTS (SELECT 1 FROM uplata u JOIN prijava p "
                        + "ON p.id = u.prijava_id WHERE p.student_id = ?))", studentId, studentId)
                .getFirst() == 1L;
    }
}
