package ba.sczenica.esekretar.dao;

import ba.sczenica.esekretar.model.Prijava;
import ba.sczenica.esekretar.model.StatusPrijave;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

/** Prijava za AG (FR-06). update ne mijenja status: status ide samo preko updateStatus. */
public interface PrijavaDao extends CrudDao<Prijava, Long> {

    Optional<Prijava> findByStudentAndGodina(Long studentId, Long godinaId);

    /** Sve prijave studenta, najnovija AG prva (s nazivom AG). */
    List<Prijava> findByStudent(Long studentId);

    List<Prijava> findByGodinaAndStatus(Long godinaId, StatusPrijave status);

    /**
     * SELECT ... FOR UPDATE samo nad redom prijave (AG se ne zaključava); poziva se samo unutar transakcije.
     * Uplate i promjene smještaja jedne prijave tako idu jedna za drugom.
     */
    Optional<Prijava> zakljucajZaIzmjenu(Long prijavaId);

    void updateStatus(Long prijavaId, StatusPrijave status);

    /** Oznaka "primljen sa liste čekanja" (FR-10); status se mijenja posebno, preko updateStatus. */
    void oznaciPrimljenNaknadno(Long prijavaId);

    void updateRazlogOdbijanja(Long prijavaId, String razlog);

    /** Samo bodovi (izmjena ranga na listi čekanja), ostala polja prijave ostaju. */
    void updateBodovi(Long prijavaId, BigDecimal bodovi);

    /** Da li broj ugovora već postoji u AG; osimPrijavaId se preskače (null pri unosu). */
    boolean existsBrojUgovora(Long godinaId, String brojUgovora, Long osimPrijavaId);
}
