package ba.sczenica.esekretar.dao;

import ba.sczenica.esekretar.model.CijenaSmjestaja;
import java.util.List;
import java.util.Optional;

public interface CijenaSmjestajaDao {

    Optional<CijenaSmjestaja> findByGodina(Long godinaId);

    /** Insert ako id == null (postavlja id), inače update. */
    void save(CijenaSmjestaja cijena);

    /** Sve cijene s nazivom AG, najnovija AG prva. */
    List<CijenaSmjestaja> findHistorija();

    void deleteByGodina(Long godinaId);
}
