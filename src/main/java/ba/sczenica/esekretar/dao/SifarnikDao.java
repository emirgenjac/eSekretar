package ba.sczenica.esekretar.dao;

import ba.sczenica.esekretar.model.Fakultet;
import ba.sczenica.esekretar.model.Kanton;
import java.util.List;

public interface SifarnikDao {

    List<Kanton> findKantoni();

    List<Fakultet> findFakulteti(boolean samoAktivni);
}
