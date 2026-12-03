package ba.sczenica.esekretar.dao;

import ba.sczenica.esekretar.model.Prijava;
import ba.sczenica.esekretar.model.StatusPrijave;
import java.util.List;
import java.util.Optional;

/** Prijava za AG (FR-06). update ne mijenja status: status ide samo preko updateStatus. */
public interface PrijavaDao extends CrudDao<Prijava, Long> {

    Optional<Prijava> findByStudentAndGodina(Long studentId, Long godinaId);

    /** Sve prijave studenta, najnovija AG prva (s nazivom AG). */
    List<Prijava> findByStudent(Long studentId);

    List<Prijava> findByGodinaAndStatus(Long godinaId, StatusPrijave status);

    void updateStatus(Long prijavaId, StatusPrijave status);

    /** Da li broj ugovora već postoji u AG; osimPrijavaId se preskače (null pri unosu). */
    boolean existsBrojUgovora(Long godinaId, String brojUgovora, Long osimPrijavaId);
}
