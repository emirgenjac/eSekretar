package ba.sczenica.esekretar.dao;

import ba.sczenica.esekretar.model.Fotografija;
import java.util.Optional;

public interface FotografijaDao {

    Optional<Fotografija> findByStudent(Long studentId);

    /** Upisuje ili zamjenjuje fotografiju studenta. */
    void save(Fotografija foto);

    void delete(Long studentId);
}
