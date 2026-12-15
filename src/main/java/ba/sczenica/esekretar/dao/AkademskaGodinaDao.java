package ba.sczenica.esekretar.dao;

import ba.sczenica.esekretar.model.AkademskaGodina;
import java.util.Map;
import java.util.Optional;

public interface AkademskaGodinaDao extends CrudDao<AkademskaGodina, Long> {

    Optional<AkademskaGodina> findAktivna();

    Optional<AkademskaGodina> findByNaziv(String naziv);

    /**
     * SELECT ... FOR UPDATE nad svim AG; poziva se samo unutar transakcije. Dva istovremena upisa AG
     * tako čekaju jedan drugog, pa drugi vidi AG koju je prvi upravo potvrdio (BUGOVI.md 9).
     */
    void zakljucajSve();

    /** Skida oznaku aktivne sa svih AG i postavlja je na zadanu. Pozivati u transakciji. */
    void postaviAktivnu(Long godinaId);

    /** Broj prijava po AG (ključ = akademska_godina_id); AG bez prijava nema ključ. */
    Map<Long, Integer> countPrijavePoGodini();
}
