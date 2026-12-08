package ba.sczenica.esekretar.dao;

import ba.sczenica.esekretar.model.UpitSablon;
import java.util.List;
import java.util.Optional;

public interface UpitSablonDao {

    List<UpitSablon> lista();

    Optional<UpitSablon> nadji(long id);

    Optional<UpitSablon> nadjiPoNazivu(String naziv);

    long ubaci(String naziv, String definicija, Long korisnikId);

    void azuriraj(long id, String definicija);

    void obrisi(long id);
}
