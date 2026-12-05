package ba.sczenica.esekretar.service;

import ba.sczenica.esekretar.dao.AuditDao;
import ba.sczenica.esekretar.model.AkcijaAudita;
import ba.sczenica.esekretar.model.AuditFilter;
import ba.sczenica.esekretar.model.AuditZapis;
import ba.sczenica.esekretar.model.PodrucjeAudita;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Audit log (Z-03, FR-22, UC-23): upis promjena i pretraga za ekran "Historija promjena".
 * Korisnik se uzima iz sesije; redovi se nikad ne mijenjaju ni brišu.
 */
public class AuditService implements Audit {

    /** Najviše redova na ekranu; za starije promjene treba suziti filter. */
    public static final int MAX_REDOVA = 1000;
    static final int MAX_OPIS = 1000;

    private static final Logger log = LoggerFactory.getLogger(AuditService.class);

    private final AuditDao auditDao;
    private final Supplier<Long> trenutniKorisnik;

    public AuditService(AuditDao auditDao, Supplier<Long> trenutniKorisnik) {
        this.auditDao = Objects.requireNonNull(auditDao);
        this.trenutniKorisnik = Objects.requireNonNull(trenutniKorisnik);
    }

    @Override
    public void zabiljezi(AkcijaAudita akcija, PodrucjeAudita podrucje, Long entitetId, String opis) {
        Objects.requireNonNull(akcija, "akcija");
        Objects.requireNonNull(podrucje, "podrucje");
        try {
            auditDao.insert(trenutniKorisnik.get(), akcija, podrucje, entitetId, skrati(opis));
        } catch (RuntimeException e) {
            log.warn("Upis u historiju promjena nije uspio: {} {} {}", akcija, podrucje, entitetId, e);
        }
    }

    @Override
    public String studentPrijave(Long prijavaId) {
        try {
            return auditDao.imeStudentaZaPrijavu(prijavaId).orElse("prijava " + prijavaId);
        } catch (RuntimeException e) {
            log.warn("Ne mogu pročitati ime studenta za prijavu {}", prijavaId, e);
            return "prijava " + prijavaId;
        }
    }

    @Override
    public String student(Long studentId) {
        try {
            return auditDao.imeStudenta(studentId).orElse("student " + studentId);
        } catch (RuntimeException e) {
            log.warn("Ne mogu pročitati ime studenta {}", studentId, e);
            return "student " + studentId;
        }
    }

    /** Historija za ekran, najnovije prvo, najviše {@link #MAX_REDOVA} redova. */
    public List<AuditZapis> pretrazi(AuditFilter filter) {
        AuditFilter f = filter == null ? AuditFilter.svi() : filter;
        if (f.od() != null && f.doDatum() != null && f.od().isAfter(f.doDatum())) {
            throw new ValidacijaException(Map.of("od", "Datum \"od\" je poslije datuma \"do\"."));
        }
        return auditDao.pretrazi(f, MAX_REDOVA);
    }

    static String skrati(String opis) {
        if (opis == null || opis.isBlank()) {
            return "-";
        }
        String s = opis.strip();
        return s.length() <= MAX_OPIS ? s : s.substring(0, MAX_OPIS - 1) + "…";
    }
}
