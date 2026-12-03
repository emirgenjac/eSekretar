package ba.sczenica.esekretar.dao;

import ba.sczenica.esekretar.model.Boravak;
import ba.sczenica.esekretar.model.Uplata;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/** Uplate (FR-12). Baza dozvoljava jednu uplatu po mjesecu prijave i ne dozvoljava VIII i IX. */
public interface UplataDao extends CrudDao<Uplata, Long> {

    List<Uplata> findByPrijava(Long prijavaId);

    Optional<Uplata> findByPrijavaAndMjesec(Long prijavaId, int mjesec);

    /** Sve uplate prijava jedne AG. */
    List<Uplata> findByGodina(Long godinaId);

    /** Svi smještaji (i razduženi) prijava AG sa studentom i brojem sobe, po prezimenu, imenu i datumu. */
    List<Boravak> findBoravci(Long godinaId);

    /** Smještaji jedne prijave, po datumu zaduženja. */
    List<Boravak> findBoravciPrijave(Long prijavaId);

    /** Zbir uplata AG s datumom uplate u periodu (uključivo). */
    BigDecimal zbirUplacenog(Long godinaId, LocalDate od, LocalDate doDatuma);
}
