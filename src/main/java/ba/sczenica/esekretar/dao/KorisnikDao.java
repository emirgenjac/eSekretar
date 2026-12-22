package ba.sczenica.esekretar.dao;

import ba.sczenica.esekretar.model.Korisnik;
import ba.sczenica.esekretar.model.Tema;
import java.util.List;
import java.util.Optional;

/** Pristup nalogu (FR-01, FR-03). */
public interface KorisnikDao {

    Optional<Korisnik> findById(Long id);

    Optional<Korisnik> findByEmail(String email);

    List<Korisnik> findAll();

    /**
     * SELECT ... FOR UPDATE nad svim nalozima; poziva se samo unutar transakcije. Dvije istovremene
     * deaktivacije tako ne mogu obje proći provjeru "mora ostati bar jedan aktivan nalog" (BUGOVI.md 24).
     */
    void zakljucajSve();

    Long insert(Korisnik korisnik);

    /** E-mail, ime, aktivan i, ako je promijenjena, lozinka. */
    void updateNalog(Korisnik korisnik);

    /**
     * Snima polja koja mijenja prijava: hash, zastavicu promjene lozinke, brojač,
     * zaključavanje i vrijeme prijave.
     */
    void updatePrijava(Korisnik korisnik);

    void updateTema(Long id, Tema tema);
}
