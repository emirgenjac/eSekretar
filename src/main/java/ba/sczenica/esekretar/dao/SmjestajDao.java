package ba.sczenica.esekretar.dao;

import ba.sczenica.esekretar.model.KandidatZaSmjestaj;
import ba.sczenica.esekretar.model.RazlogRazduzenja;
import ba.sczenica.esekretar.model.Smjestaj;
import ba.sczenica.esekretar.model.Spol;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/** Smještaj (FR-09). Aktivan = datum_razduzenja IS NULL; baza dozvoljava najviše jedan aktivan po prijavi. */
public interface SmjestajDao extends CrudDao<Smjestaj, Long> {

    /** Aktivni smještaj prijave, ako postoji. */
    Optional<Smjestaj> findAktivni(Long prijavaId);

    /** Svi smještaji prijave, po datumu zaduženja. */
    List<Smjestaj> findByPrijava(Long prijavaId);

    /** Broj aktivnih zaduženja u sobi (zauzeta mjesta). */
    int brojAktivnih(Long sobaId);

    /** Zatvara smještaj: upisuje datum i razlog razduženja. */
    void razduzi(Long smjestajId, LocalDate datum, RazlogRazduzenja razlog);

    /** Spol studenta čija je prijava. */
    Optional<Spol> findSpolStudenta(Long prijavaId);

    /** Različiti spolovi studenata koji trenutno stanuju u sobi. Prazno ako je soba prazna. */
    List<Spol> findSpoloviStanara(Long sobaId);

    /** PRIJAVLJEN/PRIMLJEN prijave AG bez aktivnog smještaja, datog spola, po prezimenu i imenu. */
    List<KandidatZaSmjestaj> findKandidati(Long godinaId, Spol spol);
}
