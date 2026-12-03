package ba.sczenica.esekretar.dao;

import ba.sczenica.esekretar.model.PrijavaStatusHistorija;
import java.util.List;

public interface PrijavaStatusHistorijaDao {

    Long insert(PrijavaStatusHistorija zapis);

    /** Historija prijave, najstarija promjena prva. */
    List<PrijavaStatusHistorija> findByPrijava(Long prijavaId);
}
