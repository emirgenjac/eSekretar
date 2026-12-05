package ba.sczenica.esekretar.dao;

import ba.sczenica.esekretar.model.KandidatZaPrenos;
import java.util.List;

/** Kandidati za prenos u novu AG (M-04, FR-13). */
public interface PrenosDao {

    /**
     * Sve prijave izvorne AG s podacima studenta, zadnjom sobom i oznakom da li student već ima prijavu
     * u ciljnoj AG. Filtriranje po statusu radi servis. Dug je null (računa ga servis uplata).
     */
    List<KandidatZaPrenos> findKandidati(Long izGodinaId, Long uGodinaId);
}
