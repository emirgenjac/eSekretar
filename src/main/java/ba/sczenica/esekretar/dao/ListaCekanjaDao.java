package ba.sczenica.esekretar.dao;

import ba.sczenica.esekretar.model.RedListeCekanja;
import java.util.List;

/** Pregled liste čekanja (FR-10). Lista nije posebna tabela, nego prijave po statusu (ER model §6). */
public interface ListaCekanjaDao {

    /**
     * Prijave AG koje su na listi čekanja, odbijene ili primljene naknadno, s podacima studenta i sobom
     * aktivnog smještaja. Redoslijed je po prezimenu; rang računa servis. Rang u vraćenim redovima je 0.
     */
    List<RedListeCekanja> findByGodina(Long godinaId);
}
