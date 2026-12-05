package ba.sczenica.esekretar.dao;

import ba.sczenica.esekretar.model.AkcijaAudita;
import ba.sczenica.esekretar.model.AuditFilter;
import ba.sczenica.esekretar.model.AuditZapis;
import ba.sczenica.esekretar.model.PodrucjeAudita;
import java.util.List;
import java.util.Optional;

/** Audit log (Z-03, FR-22). Redovi se samo dodaju i čitaju. */
public interface AuditDao {

    void insert(Long korisnikId, AkcijaAudita akcija, PodrucjeAudita podrucje, Long entitetId, String opis);

    /** Najnoviji prvi, najviše {@code limit} redova. */
    List<AuditZapis> pretrazi(AuditFilter filter, int limit);

    /** "Prezime Ime" studenta čija je prijava, za opis promjene. */
    Optional<String> imeStudentaZaPrijavu(Long prijavaId);

    /** "Prezime Ime" studenta. */
    Optional<String> imeStudenta(Long studentId);
}
