package ba.sczenica.esekretar.dao.impl;

import ba.sczenica.esekretar.dao.PrijavaDao;
import ba.sczenica.esekretar.model.Prijava;
import ba.sczenica.esekretar.model.StatusPrijave;
import ba.sczenica.esekretar.util.TransactionManager;
import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public class JdbcPrijavaDao extends JdbcBaseDao<Prijava> implements PrijavaDao {

    private static final String SELECT = "SELECT p.id, p.student_id, p.akademska_godina_id, p.status, p.fakultet, "
            + "p.godina_studija_ciklus, p.trajanje_studija, p.godina_upisa, p.datum_prijave, p.broj_ugovora, "
            + "p.broj_kartice, p.ljekarsko_uvjerenje, p.fakultetsko_uvjerenje, p.bodovi, p.primljen_naknadno, "
            + "p.razlog_odbijanja, p.prethodna_prijava_id, p.napomena, p.kreirano, p.izmijenjeno, "
            + "ag.naziv AS naziv_godine "
            + "FROM prijava p JOIN akademska_godina ag ON ag.id = p.akademska_godina_id ";

    private final MapperDao<Long> broj;

    public JdbcPrijavaDao(TransactionManager tx) {
        super(tx);
        this.broj = new MapperDao<>(tx, rs -> rs.getLong(1));
    }

    @Override
    protected Prijava mapRow(ResultSet rs) throws SQLException {
        Prijava p = new Prijava();
        p.setId(rs.getLong("id"));
        p.setStudentId(rs.getLong("student_id"));
        p.setAkademskaGodinaId(rs.getLong("akademska_godina_id"));
        p.setStatus(StatusPrijave.valueOf(rs.getString("status")));
        p.setFakultet(rs.getString("fakultet"));
        p.setGodinaStudijaCiklus(rs.getString("godina_studija_ciklus"));
        p.setTrajanjeStudija(rs.getObject("trajanje_studija", Integer.class));
        p.setGodinaUpisa(rs.getObject("godina_upisa", Integer.class));
        p.setDatumPrijave(rs.getObject("datum_prijave", LocalDate.class));
        p.setBrojUgovora(rs.getString("broj_ugovora"));
        p.setBrojKartice(rs.getString("broj_kartice"));
        p.setLjekarskoUvjerenje(rs.getBoolean("ljekarsko_uvjerenje"));
        p.setFakultetskoUvjerenje(rs.getBoolean("fakultetsko_uvjerenje"));
        p.setBodovi(rs.getBigDecimal("bodovi"));
        p.setPrimljenNaknadno(rs.getBoolean("primljen_naknadno"));
        p.setRazlogOdbijanja(rs.getString("razlog_odbijanja"));
        p.setPrethodnaPrijavaId(rs.getObject("prethodna_prijava_id", Long.class));
        p.setNapomena(rs.getString("napomena"));
        p.setKreirano(rs.getObject("kreirano", LocalDateTime.class));
        p.setIzmijenjeno(rs.getObject("izmijenjeno", LocalDateTime.class));
        p.setNazivGodine(rs.getString("naziv_godine"));
        return p;
    }

    @Override
    public Optional<Prijava> findById(Long id) {
        return queryOne(SELECT + "WHERE p.id = ?", id);
    }

    @Override
    public Optional<Prijava> zakljucajZaIzmjenu(Long prijavaId) {
        return queryOne(SELECT + "WHERE p.id = ? FOR UPDATE OF p", prijavaId);
    }

    @Override
    public List<Prijava> findAll() {
        return query(SELECT + "ORDER BY ag.datum_od DESC, p.id");
    }

    @Override
    public Long insert(Prijava p) {
        Long id = insertAndGetId("INSERT INTO prijava (student_id, akademska_godina_id, status, fakultet, "
                        + "godina_studija_ciklus, trajanje_studija, godina_upisa, datum_prijave, broj_ugovora, "
                        + "broj_kartice, ljekarsko_uvjerenje, fakultetsko_uvjerenje, bodovi, primljen_naknadno, "
                        + "razlog_odbijanja, prethodna_prijava_id, napomena) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                p.getStudentId(), p.getAkademskaGodinaId(), p.getStatus().name(), p.getFakultet(),
                p.getGodinaStudijaCiklus(), p.getTrajanjeStudija(), p.getGodinaUpisa(), p.getDatumPrijave(),
                p.getBrojUgovora(), p.getBrojKartice(), p.isLjekarskoUvjerenje(), p.isFakultetskoUvjerenje(),
                p.getBodovi(), p.isPrimljenNaknadno(), p.getRazlogOdbijanja(), p.getPrethodnaPrijavaId(),
                p.getNapomena());
        p.setId(id);
        return id;
    }

    /** Podaci prijave bez statusa, studenta i AG (oni se ne mijenjaju formom). */
    @Override
    public void update(Prijava p) {
        update("UPDATE prijava SET fakultet = ?, godina_studija_ciklus = ?, trajanje_studija = ?, godina_upisa = ?, "
                        + "datum_prijave = ?, broj_ugovora = ?, broj_kartice = ?, ljekarsko_uvjerenje = ?, "
                        + "fakultetsko_uvjerenje = ?, bodovi = ?, napomena = ? WHERE id = ?",
                p.getFakultet(), p.getGodinaStudijaCiklus(), p.getTrajanjeStudija(), p.getGodinaUpisa(),
                p.getDatumPrijave(), p.getBrojUgovora(), p.getBrojKartice(), p.isLjekarskoUvjerenje(),
                p.isFakultetskoUvjerenje(), p.getBodovi(), p.getNapomena(), p.getId());
    }

    @Override
    public void delete(Long id) {
        update("DELETE FROM prijava WHERE id = ?", id);
    }

    @Override
    public Optional<Prijava> findByStudentAndGodina(Long studentId, Long godinaId) {
        return queryOne(SELECT + "WHERE p.student_id = ? AND p.akademska_godina_id = ?", studentId, godinaId);
    }

    @Override
    public List<Prijava> findByStudent(Long studentId) {
        return query(SELECT + "WHERE p.student_id = ? ORDER BY ag.datum_od DESC", studentId);
    }

    @Override
    public List<Prijava> findByGodinaAndStatus(Long godinaId, StatusPrijave status) {
        return query(SELECT + "WHERE p.akademska_godina_id = ? AND p.status = ? ORDER BY p.datum_prijave, p.id",
                godinaId, status.name());
    }

    @Override
    public void updateStatus(Long prijavaId, StatusPrijave status) {
        update("UPDATE prijava SET status = ? WHERE id = ?", status.name(), prijavaId);
    }

    @Override
    public void oznaciPrimljenNaknadno(Long prijavaId) {
        update("UPDATE prijava SET primljen_naknadno = TRUE WHERE id = ?", prijavaId);
    }

    @Override
    public void updateRazlogOdbijanja(Long prijavaId, String razlog) {
        update("UPDATE prijava SET razlog_odbijanja = ? WHERE id = ?", razlog, prijavaId);
    }

    @Override
    public void updateBodovi(Long prijavaId, BigDecimal bodovi) {
        update("UPDATE prijava SET bodovi = ? WHERE id = ?", bodovi, prijavaId);
    }

    @Override
    public boolean existsBrojUgovora(Long godinaId, String brojUgovora, Long osimPrijavaId) {
        return broj.query("SELECT COUNT(*) FROM prijava WHERE akademska_godina_id = ? AND broj_ugovora = ? "
                        + "AND (? IS NULL OR id <> ?)", godinaId, brojUgovora, osimPrijavaId, osimPrijavaId)
                .getFirst() > 0;
    }
}
