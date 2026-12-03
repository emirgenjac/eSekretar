package ba.sczenica.esekretar.dao;

import ba.sczenica.esekretar.model.Korisnik;
import java.util.Optional;

/** Pristup nalogu za prijavu. Ekran korisnika (FR-03) dolazi kasnije. */
public interface KorisnikDao {

    Optional<Korisnik> findById(Long id);

    Optional<Korisnik> findByEmail(String email);

    /**
     * Snima polja koja mijenja prijava: hash, zastavicu promjene lozinke, brojač,
     * zaključavanje i vrijeme prijave.
     */
    void updatePrijava(Korisnik korisnik);
}
