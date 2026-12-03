package ba.sczenica.esekretar.dao;

import ba.sczenica.esekretar.model.PopunjenostSobe;
import ba.sczenica.esekretar.model.Soba;
import ba.sczenica.esekretar.model.StanarSobe;

import java.util.List;
import java.util.Optional;

/** DAO za tabelu soba (FR-07, FR-08). */
public interface SobaDao extends CrudDao<Soba, Long> {

    List<Soba> findBySprat(int sprat);

    Optional<Soba> findByBroj(String broj);

    /** SELECT ... FOR UPDATE; poziva se samo unutar transakcije. */
    Soba zakljucajZaIzmjenu(Long sobaId);

    /** Sve sobe sa brojem aktivnih zaduženja, poredano po spratu i broju. */
    List<PopunjenostSobe> findPopunjenost();

    Optional<PopunjenostSobe> findPopunjenost(Long sobaId);

    /** Da li je soba ikad imala smještaj (aktivan ili razdužen). */
    boolean imaSmjestaj(Long sobaId);

    /** Trenutni stanari (datum_razduzenja IS NULL), po datumu zaduženja. */
    List<StanarSobe> findStanari(Long sobaId);

    /** Razduženi iz sobe, najnoviji prvi. */
    List<StanarSobe> findHistorija(Long sobaId);
}
