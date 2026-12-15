package ba.sczenica.esekretar.dao;

import ba.sczenica.esekretar.model.Notifikacija;
import java.util.List;
import java.util.Optional;

public interface NotifikacijaDao {

    List<Notifikacija> lista(int limit);

    int brojNeprocitanih();

    /** Nepročitana notifikacija datog tipa, ako postoji. */
    Optional<Notifikacija> aktivnaPoTipu(String tip);

    Long insert(Notifikacija notifikacija);

    void izmijeniTekst(Long id, String naslov, String poruka);

    void oznaciProcitano(Long id);

    void oznaciProcitanePoTipu(String tip);

    void obrisi(Long id);
}
