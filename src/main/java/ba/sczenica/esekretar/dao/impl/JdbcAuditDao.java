package ba.sczenica.esekretar.dao.impl;

import ba.sczenica.esekretar.dao.AuditDao;
import ba.sczenica.esekretar.model.AkcijaAudita;
import ba.sczenica.esekretar.model.AuditFilter;
import ba.sczenica.esekretar.model.AuditZapis;
import ba.sczenica.esekretar.model.PodrucjeAudita;
import ba.sczenica.esekretar.util.TransactionManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class JdbcAuditDao extends JdbcBaseDao<AuditZapis> implements AuditDao {

    public JdbcAuditDao(TransactionManager tx) {
        super(tx);
    }

    @Override
    protected AuditZapis mapRow(ResultSet rs) throws SQLException {
        return new AuditZapis(
                rs.getLong("id"),
                rs.getObject("vrijeme", LocalDateTime.class),
                rs.getObject("korisnik_id", Long.class),
                rs.getString("korisnik"),
                enumIliNull(AkcijaAudita.class, rs.getString("akcija")),
                enumIliNull(PodrucjeAudita.class, rs.getString("podrucje")),
                rs.getObject("entitet_id", Long.class),
                rs.getString("opis"));
    }

    @Override
    public void insert(Long korisnikId, AkcijaAudita akcija, PodrucjeAudita podrucje, Long entitetId, String opis) {
        update("INSERT INTO audit_log (korisnik_id, akcija, podrucje, entitet_id, opis) VALUES (?, ?, ?, ?, ?)",
                korisnikId, akcija.name(), podrucje.name(), entitetId, opis);
    }

    @Override
    public List<AuditZapis> pretrazi(AuditFilter f, int limit) {
        StringBuilder sql = new StringBuilder("""
                SELECT a.id, a.vrijeme, a.korisnik_id, k.prikazno_ime AS korisnik, a.akcija, a.podrucje,
                       a.entitet_id, a.opis
                FROM audit_log a
                LEFT JOIN korisnik k ON k.id = a.korisnik_id
                WHERE 1 = 1
                """);
        List<Object> params = new ArrayList<>();
        if (f.od() != null) {
            sql.append(" AND a.vrijeme >= ?");
            params.add(f.od().atStartOfDay());
        }
        if (f.doDatum() != null) {
            sql.append(" AND a.vrijeme < ?");
            params.add(f.doDatum().plusDays(1).atStartOfDay());
        }
        if (f.podrucje() != null) {
            sql.append(" AND a.podrucje = ?");
            params.add(f.podrucje().name());
        }
        if (f.korisnikId() != null) {
            sql.append(" AND a.korisnik_id = ?");
            params.add(f.korisnikId());
        }
        if (f.tekst() != null && !f.tekst().isBlank()) {
            sql.append(" AND a.opis LIKE ? ESCAPE '!'");
            params.add("%" + escapeLike(f.tekst().strip()) + "%");
        }
        // id kao drugi ključ: više promjena u istoj sekundi ostaje u redoslijedu upisa.
        sql.append(" ORDER BY a.vrijeme DESC, a.id DESC LIMIT ").append(Math.max(1, limit));
        return query(sql.toString(), params.toArray());
    }

    @Override
    public Optional<String> imeStudentaZaPrijavu(Long prijavaId) {
        return prvi(queryMap("""
                SELECT CONCAT(s.prezime, ' ', s.ime) FROM prijava p JOIN student s ON s.id = p.student_id
                WHERE p.id = ?
                """, rs -> rs.getString(1), prijavaId));
    }

    @Override
    public Optional<String> imeStudenta(Long studentId) {
        return prvi(queryMap("SELECT CONCAT(prezime, ' ', ime) FROM student WHERE id = ?",
                rs -> rs.getString(1), studentId));
    }

    private static Optional<String> prvi(List<String> lista) {
        return lista.isEmpty() ? Optional.empty() : Optional.ofNullable(lista.getFirst());
    }

    static String escapeLike(String s) {
        return s.replace("!", "!!").replace("%", "!%").replace("_", "!_");
    }

    private static <E extends Enum<E>> E enumIliNull(Class<E> tip, String vrijednost) {
        try {
            return vrijednost == null ? null : Enum.valueOf(tip, vrijednost);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
